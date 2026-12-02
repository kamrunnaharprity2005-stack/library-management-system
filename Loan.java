package library.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Loan {
    public static final int FINE_PER_DAY = 5; // Taka per overdue day

    private final int id;
    private final int bookId;
    private final int memberId;
    private final LocalDate issueDate;
    private final LocalDate dueDate;
    private LocalDate returnDate; // null while the book is still out

    public Loan(int id, int bookId, int memberId, LocalDate issueDate, LocalDate dueDate, LocalDate returnDate) {
        this.id = id;
        this.bookId = bookId;
        this.memberId = memberId;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.returnDate = returnDate;
    }

    public int getId() { return id; }
    public int getBookId() { return bookId; }
    public int getMemberId() { return memberId; }
    public LocalDate getIssueDate() { return issueDate; }
    public LocalDate getDueDate() { return dueDate; }
    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }

    public boolean isActive() { return returnDate == null; }

    /** Fine as of the given day. For returned books the fine is fixed at the return date. */
    public int fineAsOf(LocalDate today) {
        LocalDate end = returnDate != null ? returnDate : today;
        long lateDays = ChronoUnit.DAYS.between(dueDate, end);
        return lateDays > 0 ? (int) lateDays * FINE_PER_DAY : 0;
    }

    public boolean isOverdue(LocalDate today) {
        return isActive() && today.isAfter(dueDate);
    }

    @Override
    public String toString() {
        return id + "|" + bookId + "|" + memberId + "|" + issueDate + "|" + dueDate + "|"
                + (returnDate == null ? "" : returnDate.toString());
    }
}
