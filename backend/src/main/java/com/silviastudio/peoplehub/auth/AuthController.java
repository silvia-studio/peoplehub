package com.silviastudio.peoplehub.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.AuditLogService;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.JwtService;
import com.silviastudio.peoplehub.common.security.LoginUser;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.system.entity.SysRefreshToken;
import com.silviastudio.peoplehub.system.entity.SysUser;
import com.silviastudio.peoplehub.system.mapper.SysRefreshTokenMapper;
import com.silviastudio.peoplehub.system.mapper.SysUserMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final int MAX_FAILED = 5;
    private static final int LOCK_MINUTES = 15;

    private final SysUserMapper userMapper;
    private final SysRefreshTokenMapper refreshMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final Clock clock;

    public AuthController(SysUserMapper userMapper, SysRefreshTokenMapper refreshMapper,
                          PasswordEncoder passwordEncoder, JwtService jwtService,
                          AuditLogService auditLogService, Clock clock) {
        this.userMapper = userMapper;
        this.refreshMapper = refreshMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.clock = clock;
    }

    public record LoginReq(@NotBlank(message = "用户名不能为空") String username,
                           @NotBlank(message = "密码不能为空") String password) {}
    public record RefreshReq(@NotBlank(message = "refreshToken 不能为空") String refreshToken) {}
    public record TokenResp(String accessToken, String refreshToken, long expiresIn) {}
    public record MeResp(Long userId, String username, String displayName, Long employeeId,
                         Set<String> roles, Set<String> permissions, boolean superAdmin) {}
    public record PasswordReq(
            @NotBlank(message = "原密码不能为空") String oldPassword,
            @NotBlank(message = "新密码不能为空")
            @Size(min = 8, max = 64, message = "新密码长度需在 8~64 位之间")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "新密码须同时包含字母和数字")
            String newPassword) {}

    @PostMapping("/login")
    public ApiResponse<TokenResp> login(@Valid @RequestBody LoginReq req) {
        long start = System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now(clock);
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.username().trim()));
        if (user == null) {
            auditLogService.recordFor(null, req.username(), "auth", "login", req.username(),
                    false, "用户名或密码错误", System.currentTimeMillis() - start);
            throw new BizException(HttpStatus.BAD_REQUEST, "用户名或密码错误");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            auditLogService.recordFor(user.getId(), user.getUsername(), "auth", "login", user.getUsername(),
                    false, "账号已停用", System.currentTimeMillis() - start);
            throw new BizException(HttpStatus.BAD_REQUEST, "账号已停用，请联系管理员");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "登录失败次数过多，账号已锁定，请稍后再试");
        }
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            int fails = (user.getFailedCount() == null ? 0 : user.getFailedCount()) + 1;
            user.setFailedCount(fails);
            if (fails >= MAX_FAILED) {
                user.setLockedUntil(now.plusMinutes(LOCK_MINUTES));
            }
            userMapper.updateById(user);
            auditLogService.recordFor(user.getId(), user.getUsername(), "auth", "login", user.getUsername(),
                    false, "密码错误(" + fails + ")", System.currentTimeMillis() - start);
            throw new BizException(HttpStatus.BAD_REQUEST,
                    fails >= MAX_FAILED ? "连续失败 5 次，账号已锁定 15 分钟" : "用户名或密码错误");
        }

        user.setFailedCount(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        userMapper.updateById(user);

        TokenResp tokens = issueTokens(user, now);
        auditLogService.recordFor(user.getId(), user.getUsername(), "auth", "login", user.getUsername(),
                true, null, System.currentTimeMillis() - start);
        return ApiResponse.ok(tokens);
    }

    @PostMapping("/refresh")
    @Transactional
    public ApiResponse<TokenResp> refresh(@Valid @RequestBody RefreshReq req) {
        LocalDateTime now = LocalDateTime.now(clock);
        String hash = jwtService.hashRefreshToken(req.refreshToken());
        SysRefreshToken stored = refreshMapper.selectOne(new LambdaQueryWrapper<SysRefreshToken>()
                .eq(SysRefreshToken::getTokenHash, hash));
        if (stored == null || Integer.valueOf(1).equals(stored.getRevoked())
                || stored.getExpiresAt().isBefore(now)) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "登录已过期，请重新登录");
        }
        SysUser user = userMapper.selectById(stored.getUserId());
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "账号不可用");
        }
        stored.setRevoked(1);
        refreshMapper.updateById(stored);
        return ApiResponse.ok(issueTokens(user, now));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestBody(required = false) RefreshReq req) {
        if (req != null && req.refreshToken() != null && !req.refreshToken().isBlank()) {
            String hash = jwtService.hashRefreshToken(req.refreshToken());
            SysRefreshToken stored = refreshMapper.selectOne(new LambdaQueryWrapper<SysRefreshToken>()
                    .eq(SysRefreshToken::getTokenHash, hash));
            if (stored != null) {
                stored.setRevoked(1);
                refreshMapper.updateById(stored);
            }
        }
        return ApiResponse.ok();
    }

    @GetMapping("/me")
    public ApiResponse<MeResp> me() {
        LoginUser u = SecurityUtils.currentUser();
        return ApiResponse.ok(new MeResp(u.userId(), u.username(), u.displayName(), u.employeeId(),
                u.roleCodes(), u.permissions(), u.superAdmin()));
    }

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody PasswordReq req) {
        LoginUser u = SecurityUtils.currentUser();
        SysUser user = userMapper.selectById(u.userId());
        if (user == null || !passwordEncoder.matches(req.oldPassword(), user.getPasswordHash())) {
            throw BizException.badRequest("原密码不正确");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userMapper.updateById(user);
        auditLogService.record("auth", "changePassword", u.username(), true, null, 0);
        return ApiResponse.ok();
    }

    private TokenResp issueTokens(SysUser user, LocalDateTime now) {
        String access = jwtService.createAccessToken(user.getId(), user.getUsername());
        String refresh = jwtService.generateRefreshToken();
        SysRefreshToken entity = new SysRefreshToken();
        entity.setUserId(user.getId());
        entity.setTokenHash(jwtService.hashRefreshToken(refresh));
        entity.setExpiresAt(now.plusSeconds(jwtService.getRefreshExpiresInSeconds()));
        entity.setRevoked(0);
        entity.setCreatedAt(now);
        refreshMapper.insert(entity);
        return new TokenResp(access, refresh, jwtService.getAccessExpiresInSeconds());
    }
}
