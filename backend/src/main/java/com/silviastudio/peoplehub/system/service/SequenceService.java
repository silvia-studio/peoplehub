package com.silviastudio.peoplehub.system.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 简单可靠的自增序列号服务（兼容 H2 和 MySQL）。
 */
@Service
public class SequenceService {

    private final JdbcTemplate jdbc;

    public SequenceService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public synchronized long nextVal(String name) {
        int updated = jdbc.update("UPDATE sys_sequence SET current_value = current_value + 1 WHERE name = ?", name);
        if (updated == 0) {
            jdbc.update("INSERT INTO sys_sequence (name, current_value) VALUES (?, 1)", name);
            return 1L;
        }
        Long val = jdbc.queryForObject("SELECT current_value FROM sys_sequence WHERE name = ?", Long.class, name);
        return val == null ? 1L : val;
    }

    public String nextEmpNo() {
        return String.format("PH%06d", nextVal("EMP_NO"));
    }

    public String nextContractNo(int year) {
        return String.format("HT-%d-%04d", year, nextVal("CONTRACT_NO_" + year));
    }
}
