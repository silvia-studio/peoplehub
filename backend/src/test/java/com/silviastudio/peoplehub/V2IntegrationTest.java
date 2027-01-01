package com.silviastudio.peoplehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.silviastudio.peoplehub.leave.service.LeaveService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:peoplehub_v2_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "peoplehub.demo-data=true"
})
class V2IntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper om;

    private String login(String u, String p) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + u + "\",\"password\":\"" + p + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/data/accessToken").asText();
    }

    private LocalDate nextWorkday(LocalDate from) {
        LocalDate d = from;
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY
                || (d.getMonthValue() == 1 && d.getDayOfMonth() == 1)) {
            d = d.plusDays(1);
        }
        return d;
    }

    @Test
    void legalAnnualLeaveRules() {
        assertThat(LeaveService.legalAnnualDays(LocalDate.of(2026, 6, 1), LocalDate.of(2027, 1, 1))).isEqualTo(0);
        assertThat(LeaveService.legalAnnualDays(LocalDate.of(2024, 1, 1), LocalDate.of(2027, 1, 1))).isEqualTo(5);
        assertThat(LeaveService.legalAnnualDays(LocalDate.of(2015, 1, 1), LocalDate.of(2027, 1, 1))).isEqualTo(10);
        assertThat(LeaveService.legalAnnualDays(LocalDate.of(2005, 1, 1), LocalDate.of(2027, 1, 1))).isEqualTo(15);
    }

    @Test
    void leaveWorkflowAndAttendanceMonthlyLock() throws Exception {
        String admin = login("admin", "Admin1234");
        LocalDate day = nextWorkday(LocalDate.now().plusDays(3));

        // 1. 发起请假（年假 1 天，林致远 id=1，已有法定年假 5 天）
        MvcResult applyRes = mvc.perform(post("/api/leave/requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeId":1,"leaveTypeCode":"ANNUAL","startDate":"%s","endDate":"%s",
                                 "startHalf":"AM","endHalf":"PM","reason":"休息一天"}
                                """.formatted(day, day)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.days").value(1.0))
                .andReturn();
        long wfId = om.readTree(applyRes.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .at("/data/workflowInstanceId").asLong();

        // 2. 查待办并审批通过 → 请假自动 APPROVED 且扣减年假
        MvcResult taskRes = mvc.perform(get("/api/workflow/tasks?mode=todo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tasks = om.readTree(taskRes.getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/data");
        long taskId = tasks.get(0).get("id").asLong();

        mvc.perform(post("/api/workflow/tasks/" + taskId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"同意\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        mvc.perform(get("/api/workflow/instances/" + wfId).header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // 3. 考勤打卡 → 加班申请 → 重算月报 → 锁定月报后拒绝重算
        String month = YearMonth.now().toString();
        mvc.perform(post("/api/attendance/punches")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":1,\"punchType\":\"IN\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/attendance/recalculate?month=" + month)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk());

        mvc.perform(get("/api/attendance/monthly?month=" + month)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(6));

        mvc.perform(post("/api/attendance/monthly/lock?month=" + month + "&locked=true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk());

        // 锁定后拒绝重算
        mvc.perform(post("/api/attendance/recalculate?month=" + month)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isBadRequest());
    }
}
