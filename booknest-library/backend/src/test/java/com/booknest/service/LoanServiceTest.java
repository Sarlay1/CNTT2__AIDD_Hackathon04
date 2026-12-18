package com.booknest.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;

class LoanServiceTest {
  @Mock private LoanRepository loanRepository;
  @Mock private BookRepository bookRepository;
  @Mock private MemberRepository memberRepository;
  @Mock private RenewalLogRepository renewalLogRepository;

  private LoanService service;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    service = new LoanService(
        loanRepository, bookRepository, memberRepository, renewalLogRepository, "2026-12-22");
  }

  @Test
  void calculatesLateFineWithDoubleRateAndBookPriceCap() {
    assertEquals(28_000, LoanService.calculateLateFine(4_000, 100_000, 5));
    assertEquals(79_000, LoanService.calculateLateFine(3_000, 79_000, 22));
  }

  @Test
  void combinesTrimmedCaseInsensitiveKeywordAndMemberFilter() {
    Member member = member("1", 40);
    Book book = book(79_000, 3_000);
    book.setTitle("Harry Potter and the Chamber of Secrets");
    Loan loan = loan(1L, member, book, LocalDate.of(2027, 1, 5), LoanStatus.RESERVED);
    when(memberRepository.existsById(1L)).thenReturn(true);
    when(loanRepository.findAllByOrderByIdAsc()).thenReturn(List.of(loan));

    List<Loan> result = service.listLoans(null, "  harry  ", "1");

    assertEquals(List.of(loan), result);
  }

  @Test
  void rejectsInvalidMemberFilter() {
    ApiException error = assertThrows(
        ApiException.class, () -> service.listLoans(null, null, "1.5"));

    assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
  }

  @Test
  void allowsPickupWithinThreeDayHoldWindow() {
    Loan loan = loan(
        1L, member("1", 40), book(79_000, 3_000),
        LocalDate.of(2027, 1, 5), LoanStatus.RESERVED);
    loan.setBorrowDate(LocalDate.of(2026, 12, 20));
    when(loanRepository.findById(1L)).thenReturn(java.util.Optional.of(loan));
    when(loanRepository.save(loan)).thenReturn(loan);

    Loan pickedUp = service.pickUpLoan(1L);

    assertEquals(LoanStatus.BORROWED, pickedUp.getStatus());
  }

  @Test
  void allowsRenewalThatReachesMemberQuotaAndStoresOldDueDate() {
    Member member = member("3", 5);
    Book book = book(79_000, 3_000);
    Loan loan = loan(10L, member, book, LocalDate.of(2026, 12, 26), LoanStatus.BORROWED);

    Loan usedLoan = loan(9L, member, book, LocalDate.of(2026, 12, 29), LoanStatus.BORROWED);
    usedLoan.setRenewedDays(7);
    when(loanRepository.findById(10L)).thenReturn(java.util.Optional.of(loan));
    when(loanRepository.findByMemberIdAndStatus(3L, LoanStatus.BORROWED))
        .thenReturn(List.of(usedLoan, loan));
    when(loanRepository.save(loan)).thenReturn(loan);
    when(renewalLogRepository.findByLoanIdOrderByIdAsc(10L)).thenReturn(List.of());

    service.renewLoan(10L, 3);

    ArgumentCaptor<RenewalLog> captor = ArgumentCaptor.forClass(RenewalLog.class);
    verify(renewalLogRepository).save(captor.capture());
    assertEquals(LocalDate.of(2026, 12, 26), captor.getValue().getOldDueDate());
    assertEquals(LocalDate.of(2026, 12, 29), captor.getValue().getNewDueDate());
  }

  @Test
  void rejectsRenewalForNonBorrowedLoan() {
    Loan loan = loan(
        1L, member("1", 40), book(79_000, 3_000),
        LocalDate.of(2027, 1, 5), LoanStatus.RESERVED);
    when(loanRepository.findById(1L)).thenReturn(java.util.Optional.of(loan));

    ApiException error = assertThrows(ApiException.class, () -> service.renewLoan(1L, 3));

    assertEquals(HttpStatus.CONFLICT, error.getStatus());
  }

  @Test
  void minorDamageChargesTenPercentAndDoesNotChangePoints() {
    Member member = member("1", 40);
    Book book = book(79_000, 3_000);
    Loan loan = loan(
        5L, member, book, LocalDate.of(2026, 12, 24), LoanStatus.BORROWED);
    when(loanRepository.findById(5L)).thenReturn(java.util.Optional.of(loan));
    when(loanRepository.save(loan)).thenReturn(loan);

    Loan returned = service.returnLoan(5L, "MINOR_DAMAGE");

    assertEquals(7_900, returned.getDamageFee());
    assertEquals(0, returned.getPointsChange());
    assertEquals(40, member.getPoints());
    verify(memberRepository).save(member);
  }

  @Test
  void goodReturnOnTimeAddsTenPoints() {
    Member member = member("1", 40);
    Book book = book(79_000, 3_000);
    Loan loan = loan(
        5L, member, book, LocalDate.of(2026, 12, 24), LoanStatus.BORROWED);
    when(loanRepository.findById(5L)).thenReturn(java.util.Optional.of(loan));
    when(loanRepository.save(loan)).thenReturn(loan);

    Loan returned = service.returnLoan(5L, "GOOD");

    assertEquals(10, returned.getPointsChange());
    assertEquals(50, member.getPoints());
  }

  @Test
  void rejectsInvalidReturnCondition() {
    Loan loan = loan(
        5L, member("1", 40), book(79_000, 3_000),
        LocalDate.of(2026, 12, 24), LoanStatus.BORROWED);
    when(loanRepository.findById(5L)).thenReturn(java.util.Optional.of(loan));

    ApiException error = assertThrows(
        ApiException.class, () -> service.returnLoan(5L, "BROKEN"));

    assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
  }

  @Test
  void reportsReturnedLoansByMemberWithLateAndFineTotals() {
    Member member = member("3", 5);
    Book book = book(79_000, 3_000);
    Loan first = loan(
        17L, member, book, LocalDate.of(2026, 12, 3), LoanStatus.RETURNED);
    first.setReturnedDate(LocalDate.of(2026, 12, 7));
    first.setRenewalFine(16_000);
    first.setLateFine(40_000);
    when(loanRepository.findByStatusAndReturnedDateBetweenOrderByMemberIdAsc(
        LoanStatus.RETURNED, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 21)))
        .thenReturn(List.of(first));

    List<java.util.Map<String, Object>> rows =
        service.memberReturnReport("2026-12-01", "2026-12-21");

    assertEquals(1, rows.get(0).get("returnedCount"));
    assertEquals(1L, rows.get(0).get("lateCount"));
    assertEquals(56_000, rows.get(0).get("totalFine"));
  }

  private Member member(String id, int points) {
    Member member = new Member();
    member.setId(Long.valueOf(id));
    member.setFullName("Test Member");
    member.setPoints(points);
    return member;
  }

  private Book book(int price, int dailyFine) {
    Book book = new Book();
    book.setId(1L);
    book.setTitle("Test Book");
    book.setAuthor("Test Author");
    book.setPrice(price);
    book.setDailyFine(dailyFine);
    return book;
  }

  private Loan loan(
      Long id, Member member, Book book, LocalDate dueDate, LoanStatus status) {
    Loan loan = new Loan();
    loan.setId(id);
    loan.setMember(member);
    loan.setBook(book);
    loan.setBorrowDate(dueDate.minusDays(14));
    loan.setDueDate(dueDate);
    loan.setStatus(status);
    return loan;
  }
}
