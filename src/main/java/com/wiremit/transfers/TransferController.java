package com.wiremit.transfers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;

@RestController
public class TransferController {

    private static final double MIN_AMOUNT = 10.00;
    private static final double MAX_AMOUNT = 1000.00;

    private final TransferRepository repository;
    private final JdbcTemplate jdbc;

    public TransferController(TransferRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    // ---------- request bodies ----------

    public record CreateTransferRequest(
            @NotNull(message = "customerId is required") Long customerId,
            @NotNull(message = "recipientId is required") Long recipientId,
            @NotNull(message = "amount is required")
            @DecimalMin(value = "10.00", message = "amount must be at least 10.00")
            @DecimalMax(value = "1000.00", message = "amount must be at most 1000.00")
            Double amount) {
    }

    // ---------- GET /health ----------

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        try {
            repository.checkDatabase();
            return ResponseEntity.ok(Map.of("status", "ok"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "error", "detail", "database unreachable"));
        }
    }

    // ---------- POST /transfers ----------

    @PostMapping("/transfers")
    public ResponseEntity<?> createTransfer(@Valid @RequestBody CreateTransferRequest req) {
        if (!repository.customerExists(req.customerId())) {
            return badRequest("Customer " + req.customerId() + " does not exist");
        }
        if (!repository.recipientBelongsTo(req.recipientId(), req.customerId())) {
            return badRequest("Recipient " + req.recipientId()
                    + " does not belong to customer " + req.customerId());
        }

        double amount = FeeCalculator.roundToCents(req.amount());
        double fee = FeeCalculator.calculateFee(amount);
        double total = FeeCalculator.calculateTotal(amount, fee);

        Transfer created = repository.insert(
                req.customerId(), req.recipientId(), amount, fee, total);

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // ---------- GET /transfers/{id} ----------

    @GetMapping("/transfers/{id}")
    public ResponseEntity<?> getTransfer(@PathVariable long id) {
        return repository.findById(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Transfer " + id + " not found")));
    }

    // ---------- PATCH /transfers/{id}/cancel ----------

    @PatchMapping("/transfers/{id}/cancel")
    public ResponseEntity<?> cancelTransfer(@PathVariable long id) {
        Transfer existing = repository.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Transfer " + id + " not found"));
        }
        int changed = repository.cancelIfPending(id);
        if (changed == 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Transfer " + id + " is " + existing.status()
                            + " and cannot be cancelled"));
        }
        return ResponseEntity.ok(repository.findByIdAfterUpdate(id));
    }

    // ---------- GET /customers/{id}/transfers ----------

    @GetMapping("/customers/{id}/transfers")
    public ResponseEntity<?> listCustomerTransfers(
            @PathVariable long id,
            @RequestParam(required = false) String status) {

        if (status != null && !status.isBlank()
                && !List.of("PENDING", "PAID", "FAILED", "CANCELLED")
                        .contains(status.toUpperCase())) {
            return badRequest("Unknown status: " + status);
        }
        return ResponseEntity.ok(repository.findByCustomer(id, status));
    }

    private ResponseEntity<Map<String, String>> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("error", message));
    }

    // ---------- error handling ----------

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(
            org.springframework.web.bind.MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .findFirst().orElse("Invalid request");
        return ResponseEntity.badRequest().body(Map.of("error", message));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}
