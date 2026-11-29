package com.flx.porto.roastflow.codeformat.repository;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CodeCounterRepository {

    private final JdbcClient jdbcClient;

    public CodeCounterRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    // One atomic statement: the row lock it takes is held until the caller commits, so concurrent creators never share a number.
    public int next(CodeType type, String scopeKey) {
        return jdbcClient.sql("""
                        INSERT INTO code_counters (code_type, scope_key, last_value) VALUES (:type, :scope, 1)
                        ON CONFLICT (code_type, scope_key) DO UPDATE SET last_value = code_counters.last_value + 1
                        RETURNING last_value
                        """)
                .param("type", type.name())
                .param("scope", scopeKey)
                .query(Integer.class)
                .single();
    }

    public int peekNext(CodeType type, String scopeKey) {
        return jdbcClient.sql("SELECT last_value FROM code_counters WHERE code_type = :type AND scope_key = :scope")
                .param("type", type.name())
                .param("scope", scopeKey)
                .query(Integer.class)
                .optional()
                .map(last -> last + 1)
                .orElse(1);
    }
}
