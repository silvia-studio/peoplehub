package com.silviastudio.peoplehub;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:peoplehub_v5_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "peoplehub.demo-data=true"
})
class V5IntegrationTest {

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

    private byte[] buildPunchExcel() throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("打卡");
            Row h = s.createRow(0);
            h.createCell(0).setCellValue("工号");
            h.createCell(1).setCellValue("时间");
            h.createCell(2).setCellValue("类型");
            h.createCell(3).setCellValue("备注");
            // 合法行
            Row r1 = s.createRow(1);
            r1.createCell(0).setCellValue("PH000001");
            r1.createCell(1).setCellValue("2027-01-04 08:55");
            r1.createCell(2).setCellValue("IN");
            r1.createCell(3).setCellValue("正常打卡");
            // 异常行（不存在的工号）
            Row r2 = s.createRow(2);
            r2.createCell(0).setCellValue("PH999999");
            r2.createCell(1).setCellValue("2027-01-04 09:00");
            r2.createCell(2).setCellValue("IN");
            wb.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void asyncFileTaskAndNotifications() throws Exception {
        String admin = login("admin", "Admin1234");

        // 1. 提交异步打卡导入任务
        MockMultipartFile file = new MockMultipartFile(
                "file", "punches.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                buildPunchExcel());
        MvcResult submit = mvc.perform(multipart("/api/file-tasks/import")
                        .file(file)
                        .param("module", "ATTENDANCE_PUNCH")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        long taskId = om.readTree(submit.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .at("/data/id").asLong();

        // 2. 等待异步任务执行完成（最多 5 秒）
        String status = "PENDING";
        for (int i = 0; i < 50; i++) {
            MvcResult poll = mvc.perform(get("/api/file-tasks/" + taskId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                    .andExpect(status().isOk())
                    .andReturn();
            status = om.readTree(poll.getResponse().getContentAsString(StandardCharsets.UTF_8))
                    .at("/data/status").asText();
            if (!"PENDING".equals(status) && !"RUNNING".equals(status)) break;
            Thread.sleep(100);
        }
        assertThat(status).isEqualTo("PARTIAL_SUCCESS");

        // 3. 验证失败明细与错误 Excel 下载
        mvc.perform(get("/api/file-tasks/" + taskId + "/errors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].rowNo").value(3));

        MvcResult errFile = mvc.perform(get("/api/file-tasks/" + taskId + "/error-file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(errFile.getResponse().getContentAsByteArray().length).isGreaterThan(1000);

        // 4. 验证自动生成站内通知 & 全部已读
        mvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(1));

        mvc.perform(post("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk());

        mvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(0));
    }
}
