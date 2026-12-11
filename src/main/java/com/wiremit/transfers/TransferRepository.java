package com.wiremit.transfers;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class TransferRepository {

    private final JdbcTemplate jdbc;

    public TransferRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Transfer> MAPPER = (rs, i) -> new Transfer(
            rs.getLong("id"),
            rs.getLong("customer_id"),
            rs.getLong("recipient_id"),
            rs.getBigDecimal("amount").doubleValue(),
            rs.getBigDecimal("fee").doubleValue(),
            rs.getBigDecimal("total").doubleValue(),
            rs.getString("status"),
            rs.getTimestamp("created_at").toLocalDateTime());

    public boolean customerExists(long customerId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM customers WHERE id = ?", Integer.class, customerId);
        return n != null && n > 0;
    }

    public boolean recipientBelongsTo(long recipientId, long customerId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM recipients WHERE id = ? AND customer_id = ?",
                Integer.class, recipientId, customerId);
        return n != null && n > 0;
    }

    public Transfer insert(long customerId, long recipientId,
                           double amount, double fee, double total) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO transfers (customer_id, recipient_id, amount, fee, total, status) "
                            + "VALUES (?, ?, ?, ?, ?, 'PENDING')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, customerId);
            ps.setLong(2, recipientId);
            ps.setBigDecimal(3, java.math.BigDecimal.valueOf(amount));
            ps.setBigDecimal(4, java.math.BigDecimal.valueOf(fee));
            ps.setBigDecimal(5, java.math.BigDecimal.valueOf(total));
            return ps;
        }, keyHolder);
        long id = keyHolder.getKey().longValue();
        return findById(id).orElseThrow();
    }

    public Optional<Transfer> findById(long id) {
        List<Transfer> rows = jdbc.query(
                "SELECT * FROM transfers WHERE id = ?", MAPPER, id);
        return rows.stream().findFirst();
    }

    /** Cancels a transfer only if it is still PENDING. Returns rows changed. */
    public int cancelIfPending(long id) {
        return jdbc.update(
                "UPDATE transfers SET status = 'CANCELLED' "
                        + "WHERE id = ? AND status = 'PENDING'", id);
    }

    public Transfer findByIdAfterUpdate(long id) {
        return findById(id).orElseThrow();
    }

    public List<Transfer> findByCustomer(long customerId, String status) {
        if (status == null || status.isBlank()) {
            return jdbc.query(
                    "SELECT * FROM transfers WHERE customer_id = ? ORDER BY created_at DESC, id DESC",
                    MAPPER, customerId);
        }
        return jdbc.query(
                "SELECT * FROM transfers WHERE customer_id = ? AND status = ? "
                        + "ORDER BY created_at DESC, id DESC",
                MAPPER, customerId, status.toUpperCase());
    }

    public void checkDatabase() {
        jdbc.queryForObject("SELECT 1", Integer.class);
    }
}
