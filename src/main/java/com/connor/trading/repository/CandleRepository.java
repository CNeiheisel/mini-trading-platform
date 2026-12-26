package com.connor.trading.repository;

import com.connor.trading.model.Candle;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;

@Repository
public class CandleRepository {

    private final JdbcTemplate jdbc;

    public CandleRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveAll(List<Candle> candles) {
        jdbc.batchUpdate(
                """
                INSERT INTO candles (symbol, window_start, open, high, low, close, tick_count)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (symbol, window_start) DO UPDATE SET
                    high = EXCLUDED.high, low = EXCLUDED.low,
                    close = EXCLUDED.close, tick_count = EXCLUDED.tick_count
                """,
                candles,
                500,
                (ps, c) -> {
                    ps.setString(1, c.symbol());
                    ps.setTimestamp(2, Timestamp.from(c.windowStart()));
                    ps.setBigDecimal(3, c.open());
                    ps.setBigDecimal(4, c.high());
                    ps.setBigDecimal(5, c.low());
                    ps.setBigDecimal(6, c.close());
                    ps.setLong(7, c.tickCount());
                });
    }

    public List<Candle> findRecent(String symbol, int limit) {
        return jdbc.query(
                """
                SELECT symbol, window_start, open, high, low, close, tick_count
                FROM candles WHERE symbol = ? ORDER BY window_start DESC LIMIT ?
                """,
                (rs, i) -> new Candle(
                        rs.getString("symbol"),
                        rs.getTimestamp("window_start").toInstant(),
                        rs.getBigDecimal("open"),
                        rs.getBigDecimal("high"),
                        rs.getBigDecimal("low"),
                        rs.getBigDecimal("close"),
                        rs.getLong("tick_count")),
                symbol, limit);
    }
}