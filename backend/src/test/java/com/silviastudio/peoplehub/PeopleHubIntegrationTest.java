package com.silviastudio.peoplehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.silviastudio.peoplehub.common.crypto.CryptoService;
import com.silviastudio.peoplehub.common.mask.MaskUtil;
import com.silviastudio.peoplehub.common.mask.SensitiveType;
import com.silviastudio.peoplehub.common.util.IdCardUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:peoplehub_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "peoplehub.demo-data=true"
})
class PeopleHubIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper om;
    @Autowired
    private CryptoService crypto;

    private String login(String username, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).at("/data/accessToken").asText();
    }

    @Test
    void cryptoAndMaskAndIdCard() {
        String id = IdCardUtil.withCheckDigit("31011519900307123");
        assertThat(IdCardUtil.isValid(id)).isTrue();
        assertThat(IdCardUtil.birthDate(id)).isEqualTo(LocalDate.of(1990, 3, 7));
        assertThat(IdCardUtil.gender(id)).isEqualTo("MALE");
        assertThat(IdCardUtil.isValid(id.substring(0, 17) + "0")).isFalse();

        String c1 = crypto.encrypt("13800138000");
        String c2 = crypto.encrypt("13800138000");
        assertThat(c1).isNotEqualTo(c2); // 随机 IV
        assertThat(crypto.decrypt(c1)).isEqualTo("13800138000");
        assertThat(crypto.hash(" 13800138000 ")).isEqualTo(crypto.hash("13800138000"));

        assertThat(MaskUtil.mask("13800138000", SensitiveType.MOBILE)).isEqualTo("138****8000");
        assertThat(MaskUtil.mask(id, SensitiveType.ID_NUMBER)).startsWith("3101").contains("****");
        assertThat(MaskUtil.mask("6222020200001234", SensitiveType.BANK_ACCOUNT)).isEqualTo("**** **** **** 1234");
    }

    @Test
    void fullCoreFlowAndDataScope() throws Exception {
        // 1. 管理员登录 & 基本接口
        String adminToken = login("admin", "Admin1234");
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.superAdmin").value(true));

        // 2. 组织架构树
        mvc.perform(get("/api/org/departments/tree").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // 3. 部门经理数据范围隔离：只能看到研发中心及子部门，看不到华北销售部陆景行
        String mgrToken = login("rd_mgr", "Mgr12345");
        MvcResult mgrList = mvc.perform(get("/api/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mgrToken))
                .andExpect(status().isOk())
                .andReturn();
        String mgrJson = mgrList.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(mgrJson).contains("林致远").contains("周明轩").doesNotContain("陆景行");

        // 4. 管理员入职新员工 → 脱敏返回 → 查看明文写审计日志
        String validId = IdCardUtil.withCheckDigit("31010119980615111");
        String onboardBody = """
                {
                  "name":"测试新员工","mobile":"13912345678","idType":"ID_CARD","idNumber":"%s",
                  "companyId":1,"deptId":2,"employmentType":"FULL_TIME",
                  "hireDate":"%s","probationMonths":3,"workLocation":"上海"
                }
                """.formatted(validId, LocalDate.now().toString());
        MvcResult created = mvc.perform(post("/api/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(onboardBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROBATION"))
                .andExpect(jsonPath("$.data.mobile").value("139****5678"))
                .andReturn();
        long empId = om.readTree(created.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).at("/data/id").asLong();

        mvc.perform(get("/api/employees/" + empId + "/sensitive?field=mobile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("13912345678"));

        // 5. 预约异动（未来生效）→ PENDING → 撤销
        String changeBody = """
                {
                  "employeeId":%d,"type":"REGULARIZE","effectiveDate":"%s",
                  "reason":"提前转正测试","payload":{"evaluation":"表现优异"}
                }
                """.formatted(empId, LocalDate.now().plusDays(10).toString());
        MvcResult chRes = mvc.perform(post("/api/changes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long changeId = om.readTree(chRes.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).at("/data/id").asLong();

        mvc.perform(post("/api/changes/" + changeId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"测试撤销\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // 6. 合同连续两次固定期限提示 suggestOpenEnded=true
        MvcResult contracts = mvc.perform(get("/api/contracts?keyword=陆景行")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode recs = om.readTree(contracts.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).at("/data/records");
        assertThat(recs.toString()).contains("\"suggestOpenEnded\":true");

        // 7. 首页看板 & 待办
        mvc.perform(get("/api/dashboard/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trend.length()").value(12));
        mvc.perform(get("/api/dashboard/todos").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 8. 审计日志已记录 viewSensitive
        mvc.perform(get("/api/system/audit-logs?action=viewSensitive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
    }
}
