package com.silviastudio.peoplehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:peoplehub_v4_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "peoplehub.demo-data=true"
})
class V4IntegrationTest {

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
    void tenantRecruitPerfAndIntegrationFlow() throws Exception {
        String admin = login("admin", "Admin1234");

        // 1. 多租户 SaaS：默认租户 + 新增租户
        mvc.perform(get("/api/tenants").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].code").value("XINGHE"));

        mvc.perform(post("/api/tenants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"DEMO\",\"name\":\"演示子公司\",\"planCode\":\"PRO\",\"maxEmployees\":200}"))
                .andExpect(status().isOk());

        // 2. 招聘看板：Offer 候选人一键转入职
        MvcResult candRes = mvc.perform(get("/api/recruit/candidates").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        long offerId = -1;
        for (JsonNode n : om.readTree(candRes.getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/data")) {
            if ("OFFER".equals(n.get("stage").asText())) offerId = n.get("id").asLong();
        }
        String validId = IdCardUtil.withCheckDigit("31010119950812123");
        mvc.perform(post("/api/recruit/candidates/" + offerId + "/convert-onboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyId\":1,\"deptId\":2,\"idNumber\":\"" + validId + "\",\"probationMonths\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.empNo").exists());

        // 3. 绩效考核：自评 -> 上级评定等级
        MvcResult revRes = mvc.perform(get("/api/perf/reviews").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        long revId = om.readTree(revRes.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .at("/data/0/id").asLong();
        mvc.perform(put("/api/perf/reviews/" + revId + "/self")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"selfSummary\":\"超额完成 Q4 目标\",\"selfScore\":92}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/perf/reviews/" + revId + "/manager")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerComment\":\"表现突出\",\"managerScore\":94,\"finalGrade\":\"A\"}"))
                .andExpect(status().isOk());

        // 4. 飞书/钉钉/企业微信 Webhook 测试投递与日志
        MvcResult intRes = mvc.perform(get("/api/integrations").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andReturn();
        long cfgId = om.readTree(intRes.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .at("/data/0/id").asLong();
        mvc.perform(post("/api/integrations/" + cfgId + "/test")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));
        mvc.perform(get("/api/integrations/logs").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }
}
