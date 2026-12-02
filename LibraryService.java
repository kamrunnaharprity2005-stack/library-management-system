package library.service;

import library.model.Book;
import library.model.Loan;
import library.model.Member;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** All business rules of the library. The UI only calls this class. */
public class LibraryService {
    public static final int MAX_ACTIVE_LOANS = 3;
    public static final int DEFAULT_LOAN_DAYS = 14;

    private final Storage storage;
    private final List<Book> books = new ArrayList<>();
    private final List<Member> members = new ArrayList<>();
    private final List<Loan> loans = new ArrayList<>();

    public LibraryService(Path dataDir) {
        this.storage = new Storage(dataDir);
        load();
        ensureDefaultAdmin();
    }

    // ---------- login ----------

    public boolean login(String username, String password) {
        String hash = hash(password);
        for (String[] row : storage.read("users.txt")) {
            if (row[0].equals(username) && row[1].equals(hash)) return true;
        }
        return false;
    }

    private void ensureDefaultAdmin() {
        if (storage.read("users.txt").isEmpty()) {
            storage.write("users.txt", List.of("admin|" + hash("admin123")));
        }
    }

    private static String hash(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------- books ----------

    public Book addBook(String title, String author, String category, int copies) {
        title = clean(title);
        author = clean(author);
        category = clean(category);
        if (title.isEmpty() || author.isEmpty()) throw new IllegalArgumentException("Title and author are required.");
        if (copies < 1) throw new IllegalArgumentException("Copies must be at least 1.");
        Book book = new Book(nextBookId(), title, author, category, copies, copies);
        books.add(book);
        save();
        return book;
    }

    public void updateBook(int id, String title, String author, String category, int totalCopies) {
        Book book = findBook(id);
        title = clean(title);
        author = clean(author);
        if (title.isEmpty() || author.isEmpty()) throw new IllegalArgumentException("Title and author are required.");
        int out = book.getTotalCopies() - book.getAvailableCopies();
        if (totalCopies < out) {
            throw new IllegalArgumentException("Total copies cannot be less than the " + out + " copies currently issued.");
        }
        book.setTitle(title);
        book.setAuthor(author);
        book.setCategory(clean(category));
        book.setTotalCopies(totalCopies);
        book.setAvailableCopies(totalCopies - out);
        save();
    }

    public void deleteBook(int id) {
        Book book = findBook(id);
        if (book.getAvailableCopies() != book.getTotalCopies()) {
            throw new IllegalStateException("This book has copies that are still issued.");
        }
        books.remove(book);
        save();
    }

    /** Case-insensitive search in title, author and category. Empty query returns all books. */
    public List<Book> searchBooks(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return books.stream()
                .filter(b -> q.isEmpty()
                        || b.getTitle().toLowerCase(Locale.ROOT).contains(q)
                        || b.getAuthor().toLowerCase(Locale.ROOT).contains(q)
                        || b.getCategory().toLowerCase(Locale.ROOT).contains(q))
                .collect(Collectors.toList());
    }

    public Book findBook(int id) {
        return books.stream().filter(b -> b.getId() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No book with ID " + id + "."));
    }

    // ---------- members ----------

    public Member addMember(String name, String phone) {
        name = clean(name);
        phone = clean(phone);
        if (name.isEmpty()) throw new IllegalArgumentException("Member name is required.");
        if (!phone.matches("\\+?[0-9]{7,15}")) throw new IllegalArgumentException("Phone must be 7 to 15 digits.");
        Member member = new Member(nextMemberId(), name, phone);
        members.add(member);
        save();
        return member;
    }

    public List<Member> getMembers() {
        return List.copyOf(members);
    }

    public Member findMember(int id) {
        return members.stream().filter(m -> m.getId() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No member with ID " + id + "."));
    }

    // ---------- issue and return ----------

    public Loan issueBook(int bookId, int memberId, LocalDate issueDate, int days) {
        Book book = findBook(bookId);
        findMember(memberId);
        if (days < 1) throw new IllegalArgumentException("Loan days must be at least 1.");
        if (book.getAvailableCopies() < 1) throw new IllegalStateException("No copy of this book is available.");
        List<Loan> active = activeLoansOf(memberId);
        if (active.size() >= MAX_ACTIVE_LOANS) {
            throw new IllegalStateException("A member can borrow at most " + MAX_ACTIVE_LOANS + " books at a time.");
        }
        if (active.stream().anyMatch(l -> l.getBookId() == bookId)) {
            throw new IllegalStateException("This member already has this book.");
        }
        Loan loan = new Loan(nextLoanId(), bookId, memberId, issueDate, issueDate.plusDays(days), null);
        loans.add(loan);
        book.setAvailableCopies(book.getAvailableCopies() - 1);
        save();
        return loan;
    }

    public Loan issueBook(int bookId, int memberId, int days) {
        return issueBook(bookId, memberId, LocalDate.now(), days);
    }

    /** Returns the loan so the caller can read the fine. */
    public Loan returnBook(int loanId, LocalDate returnDate) {
        Loan loan = loans.stream().filter(l -> l.getId() == loanId).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No loan with ID " + loanId + "."));
        if (!loan.isActive()) throw new IllegalStateException("This book is already returned.");
        loan.setReturnDate(returnDate);
        Book book = findBook(loan.getBookId());
        book.setAvailableCopies(book.getAvailableCopies() + 1);
        save();
        return loan;
    }

    public Loan returnBook(int loanId) {
        return returnBook(loanId, LocalDate.now());
    }

    public List<Loan> getActiveLoans() {
        return loans.stream().filter(Loan::isActive).collect(Collectors.toList());
    }

    public List<Loan> getOverdueLoans(LocalDate today) {
        return loans.stream().filter(l -> l.isOverdue(today)).collect(Collectors.toList());
    }

    private List<Loan> activeLoansOf(int memberId) {
        return loans.stream().filter(l -> l.isActive() && l.getMemberId() == memberId).collect(Collectors.toList());
    }

    public List<Loan> getAllLoans() {
        return List.copyOf(loans);
    }

    // ---------- persistence ----------

    private void load() {
        for (String[] r : storage.read("books.txt")) {
            books.add(new Book(Integer.parseInt(r[0]), r[1], r[2], r[3], Integer.parseInt(r[4]), Integer.parseInt(r[5])));
        }
        for (String[] r : storage.read("members.txt")) {
            members.add(new Member(Integer.parseInt(r[0]), r[1], r[2]));
        }
        for (String[] r : storage.read("loans.txt")) {
            loans.add(new Loan(Integer.parseInt(r[0]), Integer.parseInt(r[1]), Integer.parseInt(r[2]),
                    LocalDate.parse(r[3]), LocalDate.parse(r[4]), r[5].isEmpty() ? null : LocalDate.parse(r[5])));
        }
    }

    private void save() {
        storage.write("books.txt", books.stream().map(Book::toString).collect(Collectors.toList()));
        storage.write("members.txt", members.stream().map(Member::toString).collect(Collectors.toList()));
        storage.write("loans.txt", loans.stream().map(Loan::toString).collect(Collectors.toList()));
    }

    // ---------- helpers ----------

    /** Removes the separator and line breaks so a value can never break the file format. */
    private static String clean(String s) {
        return s == null ? "" : s.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
    }

    private int nextBookId() {
        return books.stream().mapToInt(Book::getId).max().orElse(0) + 1;
    }

    private int nextMemberId() {
        return members.stream().mapToInt(Member::getId).max().orElse(0) + 1;
    }

    private int nextLoanId() {
        return loans.stream().mapToInt(Loan::getId).max().orElse(0) + 1;
    }
}
