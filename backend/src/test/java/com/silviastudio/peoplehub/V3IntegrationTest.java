package com.silviastudio.peoplehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.silviastudio.peoplehub.payroll.service.PayrollCalculator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:peoplehub_v3_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "peoplehub.demo-data=true"
})
class V3IntegrationTest {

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

    @Test
    void taxBracketsAndBaseClamping() {
        assertThat(PayrollCalculator.clamp(new BigDecimal("5000"), new BigDecimal("7384"), new BigDecimal("36921")))
                .isEqualByComparingTo("7384");
        assertThat(PayrollCalculator.clamp(new BigDecimal("50000"), new BigDecimal("7384"), new BigDecimal("36921")))
                .isEqualByComparingTo("36921");

        // 0 or negative taxable income -> 0 tax
        assertThat(PayrollCalculator.calcCumulativeTax(BigDecimal.ZERO)).isEqualByComparingTo("0.00");
        // Tier 1: 30,000 * 3% = 900
        assertThat(PayrollCalculator.calcCumulativeTax(new BigDecimal("30000"))).isEqualByComparingTo("900.00");
        // Tier 2: 50,000 * 10% - 2,520 = 2,480
        assertThat(PayrollCalculator.calcCumulativeTax(new BigDecimal("50000"))).isEqualByComparingTo("2480.00");
        // Tier 3: 200,000 * 20% - 16,920 = 23,080
        assertThat(PayrollCalculator.calcCumulativeTax(new BigDecimal("200000"))).isEqualByComparingTo("23080.00");
        // Monthly withholding delta
        assertThat(PayrollCalculator.calcMonthWithholdingTax(new BigDecimal("2480"), new BigDecimal("900")))
                .isEqualByComparingTo("1580.00");
    }

    @Test
    void payrollBatchCumulativeTaxAndSelfServicePayslip() throws Exception {
        String admin = login("admin", "Admin1234");
        String rdMgr = login("rd_mgr", "Mgr12345");

        // 1. 算薪 2027-01 并锁定发放
        MvcResult b1 = mvc.perform(post("/api/payroll/batches/run?month=2027-01")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.empCount").value(6))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();
        long batch1Id = om.readTree(b1.getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/data/id").asLong();

        mvc.perform(post("/api/payroll/batches/" + batch1Id + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("LOCKED"));

        // 锁定后拒绝重算
        mvc.perform(post("/api/payroll/batches/run?month=2027-01")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/payroll/batches/" + batch1Id + "/pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        // 2. 算薪 2027-02 → 验证年度累计预扣收入翻倍
        MvcResult b2 = mvc.perform(post("/api/payroll/batches/run?month=2027-02")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        long batch2Id = om.readTree(b2.getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/data/id").asLong();

        MvcResult s2 = mvc.perform(get("/api/payroll/batches/" + batch2Id + "/slips")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode linSlip = null;
        for (JsonNode n : om.readTree(s2.getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/data")) {
            if ("林致远".equals(n.get("employeeName").asText())) linSlip = n;
        }
        assertThat(linSlip).isNotNull();
        // 林致远月应发 = 42000 + 1000 + 500 = 43500，2 月累计 = 87000
        assertThat(new BigDecimal(linSlip.get("cumIncome").asText())).isEqualByComparingTo("87000.00");
        // 林致远社保基数应封顶于上海上限 36921，而非 42000
        assertThat(new BigDecimal(linSlip.get("pensionEmp").asText())).isEqualByComparingTo("2953.68");

        // 3. 员工自助查看工资条：错误密码被拒
        mvc.perform(post("/api/payroll/my-slips")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rdMgr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Wrong123\"}"))
                .andExpect(status().isBadRequest());

        // 正确密码仅返回已发放的 2027-01（未发放的 2027-02 不可见）
        mvc.perform(post("/api/payroll/my-slips")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rdMgr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Mgr12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].monthKey").value("2027-01"));
    }
}
