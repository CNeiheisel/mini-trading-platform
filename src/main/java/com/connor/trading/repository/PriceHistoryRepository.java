package com.connor.trading.repository;

import com.connor.trading.model.Tick;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;

@Repository
public class PriceHistoryRepository {

    private final JdbcTemplate jdbc;

    public PriceHistoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveAll(List<Tick> ticks) {
        jdbc.batchUpdate(
                "INSERT INTO price_history (symbol, price, ts) VALUES (?, ?, ?)",
                ticks,
                500,
                (ps, tick) -> {
                    ps.setString(1, tick.symbol());
                    ps.setBigDecimal(2, tick.price());
                    ps.setTimestamp(3, Timestamp.from(tick.timestamp()));
                });
    }

    public List<Tick> findRecent(String symbol, int limit) {
        return jdbc.query(
                "SELECT symbol, price, ts FROM price_history WHERE symbol = ? ORDER BY ts DESC LIMIT ?",
                (rs, i) -> new Tick(
                        rs.getString("symbol"),
                        rs.getBigDecimal("price"),
                        rs.getTimestamp("ts").toInstant()),
                symbol, limit);
    }
}