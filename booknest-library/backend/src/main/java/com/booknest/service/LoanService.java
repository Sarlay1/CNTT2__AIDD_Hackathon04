package com.booknest.service;

import com.booknest.dto.CreateLoanRequest;
import com.booknest.exception.ApiException;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.model.RenewalLog;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.repository.RenewalLogRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoanService {
  public static final int LOAN_DAYS = 14;
  public static final int MAX_ACTIVE_LOANS = 3;
  public static final int HOLD_DAYS = 2;
  public static final int MAX_RENEWAL_COUNT = 2;
  public static final int MAX_EXTRA_DAYS = 7;
  public static final int MAX_OVERDUE_DAYS_TO_RENEW = 5;
  public static final int MEMBER_RENEWAL_DAY_QUOTA = 10;
  public static final int SINGLE_RATE_LATE_DAYS = 3;
  private static final List<LoanStatus> ACTIVE_STATUSES = List.of(LoanStatus.RESERVED, LoanStatus.BORROWED);

  private final LoanRepository loanRepository;
  private final BookRepository bookRepository;
  private final MemberRepository memberRepository;
  private final RenewalLogRepository renewalLogRepository;
  private final String configuredToday;

  public LoanService(
      LoanRepository loanRepository,
      BookRepository bookRepository,
      MemberRepository memberRepository,
      RenewalLogRepository renewalLogRepository,
      @Value("${booknest.today:2026-12-22}") String configuredToday) {
    this.loanRepository = loanRepository;
    this.bookRepository = bookRepository;
    this.memberRepository = memberRepository;
    this.renewalLogRepository = renewalLogRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  public static int calculateLateFine(int dailyFine, int bookPrice, long lateDays) {
    if (lateDays <= 0) return 0;
    long singleRateDays = Math.min(lateDays, SINGLE_RATE_LATE_DAYS);
    long doubleRateDays = Math.max(lateDays - SINGLE_RATE_LATE_DAYS, 0);
    long fine = singleRateDays * dailyFine + doubleRateDays * 2L * dailyFine;
    return (int) Math.min(fine, bookPrice);
  }

  public List<Book> listBooks() {
    return bookRepository.findAllByOrderByIdAsc();
  }

  public List<Member> listMembers() {
    return memberRepository.findAllByOrderByIdAsc();
  }

  public List<Loan> listLoans(String statusFilter, String keywordFilter, String memberIdFilter) {
    LoanStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = LoanStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }
    Long memberId = null;
    if (memberIdFilter != null) {
      if (!memberIdFilter.matches("^[1-9]\\d{0,18}$")) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "memberId must be a positive whole number");
      }
      try {
        memberId = Long.parseLong(memberIdFilter);
      } catch (NumberFormatException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "memberId must be a positive whole number");
      }
      if (!memberRepository.existsById(memberId)) {
        throw new ApiException(HttpStatus.NOT_FOUND, "Member not found");
      }
    }
    String keyword = keywordFilter == null ? "" : keywordFilter.trim().toLowerCase(Locale.ROOT);

    List<Loan> loans = loanRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final LoanStatus targetStatus = status;
      loans = loans.stream().filter(l -> l.getStatus() == targetStatus).toList();
    }
    if (!keyword.isEmpty()) {
      loans = loans.stream()
          .filter(l -> l.getBook().getTitle().toLowerCase(Locale.ROOT).contains(keyword))
          .toList();
    }
    if (memberId != null) {
      final Long targetMemberId = memberId;
      loans = loans.stream().filter(l -> l.getMember().getId().equals(targetMemberId)).toList();
    }
    return loans;
  }

  private Loan findLoan(Long loanId) {
    return loanRepository.findById(loanId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Loan not found"));
  }

  public Map<String, Object> getLoanDetail(Long loanId) {
    Loan loan = findLoan(loanId);
    List<RenewalLog> history = renewalLogRepository.findByLoanIdOrderByIdAsc(loanId);
    return Map.of("loan", loan, "history", history);
  }

  public Loan createLoan(CreateLoanRequest request) {
    if (request == null || request.getMemberId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "memberId is required");
    }
    if (request.getBookId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "bookId is required");
    }
    LocalDate borrowDate = parseStrictDate(request.getBorrowDate(), "borrowDate");
    if (borrowDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "borrowDate cannot be in the past");
    }
    Member member = memberRepository.findById(request.getMemberId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Member not found"));
    Book book = bookRepository.findById(request.getBookId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Book not found"));
    if (loanRepository.countByMemberIdAndStatusIn(member.getId(), ACTIVE_STATUSES) >= MAX_ACTIVE_LOANS) {
      throw new ApiException(HttpStatus.CONFLICT, "A member holds at most 3 loans (RESERVED or BORROWED)");
    }

    Loan loan = new Loan();
    loan.setBook(book);
    loan.setMember(member);
    loan.setBorrowDate(borrowDate);
    loan.setDueDate(borrowDate.plusDays(LOAN_DAYS));
    loan.setStatus(LoanStatus.RESERVED);
    return loanRepository.save(loan);
  }

  public Loan pickUpLoan(Long loanId) {
    Loan loan = findLoan(loanId);
    if (loan.getStatus() != LoanStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED loans can be picked up");
    }
    LocalDate today = getToday();
    LocalDate lastHoldDay = loan.getBorrowDate().plusDays(HOLD_DAYS);
    if (today.isBefore(loan.getBorrowDate()) || today.isAfter(lastHoldDay)) {
      throw new ApiException(HttpStatus.CONFLICT, "Pick-up is only allowed from borrowDate to borrowDate + 2 days");
    }
    loan.setStatus(LoanStatus.BORROWED);
    return loanRepository.save(loan);
  }

  @Transactional
  public Map<String, Object> renewLoan(Long loanId, Integer extraDays) {
    if (extraDays == null || extraDays < 1 || extraDays > MAX_EXTRA_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be a whole number from 1 to 7");
    }
    Loan loan = findLoan(loanId);
    if (loan.getStatus() != LoanStatus.BORROWED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BORROWED loans can be renewed");
    }
    LocalDate today = getToday();
    LocalDate oldDueDate = loan.getDueDate();
    long overdueDays = Math.max(ChronoUnit.DAYS.between(oldDueDate, today), 0);
    if (overdueDays > MAX_OVERDUE_DAYS_TO_RENEW) {
      throw new ApiException(HttpStatus.CONFLICT, "Loan is more than 5 days overdue; return the book instead");
    }
    if (loan.getRenewalCount() >= MAX_RENEWAL_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum renewal limit (2) reached");
    }
    int usedDays = loanRepository.findByMemberIdAndStatus(loan.getMember().getId(), LoanStatus.BORROWED)
        .stream()
        .mapToInt(Loan::getRenewedDays)
        .sum();
    if (usedDays + extraDays > MEMBER_RENEWAL_DAY_QUOTA) {
      throw new ApiException(HttpStatus.CONFLICT, "Member renewal quota (10 days on BORROWED loans) exceeded");
    }

    int fine = calculateLateFine(loan.getBook().getDailyFine(), loan.getBook().getPrice(), overdueDays);
    LocalDate baseDate = overdueDays > 0 ? today : oldDueDate;
    LocalDate newDueDate = baseDate.plusDays(extraDays);
    loan.setDueDate(newDueDate);
    loan.setRenewalCount(loan.getRenewalCount() + 1);
    loan.setRenewedDays(loan.getRenewedDays() + extraDays);
    loan.setRenewalFine(loan.getRenewalFine() + fine);
    Loan saved = loanRepository.save(loan);

    RenewalLog log = new RenewalLog();
    log.setLoanId(loanId);
    log.setOldDueDate(oldDueDate);
    log.setNewDueDate(newDueDate);
    log.setExtraDays(extraDays);
    log.setFine(fine);
    log.setCreatedAt(today);
    renewalLogRepository.save(log);

    List<RenewalLog> history = renewalLogRepository.findByLoanIdOrderByIdAsc(loanId);
    return Map.of("loan", saved, "fine", fine, "history", history);
  }

  @Transactional
  public Loan returnLoan(Long loanId, String condition) {
    Loan loan = findLoan(loanId);
    if (loan.getStatus() != LoanStatus.BORROWED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BORROWED loans can be returned");
    }
    if (condition == null) {
      condition = "GOOD";
    }
    if (!condition.equals("GOOD") && !condition.equals("MINOR_DAMAGE")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "condition must be GOOD or MINOR_DAMAGE");
    }

    LocalDate today = getToday();
    long lateDays = Math.max(ChronoUnit.DAYS.between(loan.getDueDate(), today), 0);
    int lateFine = calculateLateFine(loan.getBook().getDailyFine(), loan.getBook().getPrice(), lateDays);
    int damageFee = condition.equals("MINOR_DAMAGE")
        ? (loan.getBook().getPrice() + 5) / 10
        : 0;
    int pointsChange = 0;
    if (condition.equals("GOOD")) {
      if (lateDays == 0) {
        pointsChange = 10;
      } else if (lateDays >= 4) {
        pointsChange = -Math.min(10, loan.getMember().getPoints());
      }
    }

    Member member = loan.getMember();
    member.setPoints(Math.max(0, member.getPoints() + pointsChange));
    memberRepository.save(member);

    loan.setStatus(LoanStatus.RETURNED);
    loan.setLateFine(lateFine);
    loan.setDamageFee(damageFee);
    loan.setPointsChange(pointsChange);
    loan.setReturnCondition(condition);
    loan.setReturnedDate(today);
    return loanRepository.save(loan);
  }

  public List<Map<String, Object>> memberReturnReport(String fromValue, String toValue) {
    LocalDate from = parseStrictDate(fromValue, "from");
    LocalDate to = parseStrictDate(toValue, "to");
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must not be after to");
    }

    List<Loan> loans = loanRepository.findByStatusAndReturnedDateBetweenOrderByMemberIdAsc(
        LoanStatus.RETURNED, from, to);
    Map<Long, List<Loan>> grouped = new TreeMap<>();
    for (Loan loan : loans) {
      grouped.computeIfAbsent(loan.getMember().getId(), ignored -> new ArrayList<>()).add(loan);
    }

    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map.Entry<Long, List<Loan>> entry : grouped.entrySet()) {
      List<Loan> memberLoans = entry.getValue();
      Member member = memberLoans.get(0).getMember();
      long lateCount = memberLoans.stream()
          .filter(loan -> loan.getReturnedDate().isAfter(loan.getDueDate()))
          .count();
      int totalFine = memberLoans.stream()
          .mapToInt(loan -> loan.getRenewalFine() + loan.getLateFine())
          .sum();
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("memberId", member.getId());
      row.put("memberName", member.getFullName());
      row.put("returnedCount", memberLoans.size());
      row.put("lateCount", lateCount);
      row.put("totalFine", totalFine);
      rows.add(row);
    }
    return rows;
  }
}
