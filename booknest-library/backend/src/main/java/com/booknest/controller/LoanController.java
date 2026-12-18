package com.booknest.controller;

import com.booknest.dto.CreateLoanRequest;
import com.booknest.model.Loan;
import com.booknest.service.LoanService;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/loans")
public class LoanController {
  private final LoanService loanService;

  public LoanController(LoanService loanService) {
    this.loanService = loanService;
  }

  @GetMapping
  public Map<String, List<Loan>> listLoans(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String memberId) {
    return Map.of("loans", loanService.listLoans(status, keyword, memberId));
  }

  @GetMapping("/{id}")
  public Map<String, Object> getLoanDetail(@PathVariable Long id) {
    return loanService.getLoanDetail(id);
  }

  @PostMapping
  public ResponseEntity<Map<String, Loan>> createLoan(@RequestBody CreateLoanRequest request) {
    Loan created = loanService.createLoan(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("loan", created));
  }

  @PostMapping("/{id}/pickup")
  public Map<String, Loan> pickUpLoan(@PathVariable Long id) {
    return Map.of("loan", loanService.pickUpLoan(id));
  }

  @PostMapping("/{id}/renew")
  public Map<String, Object> renewLoan(
      @PathVariable Long id,
      @RequestBody(required = false) JsonNode body) {
    JsonNode value = body != null && body.isObject() ? body.get("extraDays") : null;
    Integer extraDays =
        value != null && value.isIntegralNumber() && value.canConvertToInt()
            ? value.intValue()
            : null;
    return loanService.renewLoan(id, extraDays);
  }

  @PostMapping("/{id}/return")
  public Map<String, Loan> returnLoan(
      @PathVariable Long id,
      @RequestBody(required = false) JsonNode body) {
    JsonNode value = body != null && body.isObject() ? body.get("condition") : null;
    String condition =
        value == null || value.isNull()
            ? "GOOD"
            : value.isTextual() ? value.textValue() : "INVALID";
    return Map.of("loan", loanService.returnLoan(id, condition));
  }
}
