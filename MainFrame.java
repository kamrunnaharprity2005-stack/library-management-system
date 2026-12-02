package library.ui;

import library.model.Book;
import library.model.Loan;
import library.model.Member;
import library.service.LibraryService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;

public class MainFrame extends JFrame {
    private final LibraryService service;

    private final DefaultTableModel booksModel = model("ID", "Title", "Author", "Category", "Total", "Available");
    private final DefaultTableModel membersModel = model("ID", "Name", "Phone");
    private final DefaultTableModel loansModel = model("Loan ID", "Book", "Member", "Issued", "Due", "Status");
    private final DefaultTableModel overdueModel = model("Loan ID", "Book", "Member", "Due", "Days late", "Fine (Tk)");
    private final JTable booksTable = new JTable(booksModel);
    private final JTable loansTable = new JTable(loansModel);
    private final JTextField searchField = new JTextField(20);

    public MainFrame(LibraryService service) {
        super("Library Management System");
        this.service = service;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900, 560);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Books", booksPanel());
        tabs.addTab("Members", membersPanel());
        tabs.addTab("Issue / Return", circulationPanel());
        tabs.addTab("Overdue", overduePanel());
        tabs.addChangeListener(e -> refreshAll());
        add(tabs);
        refreshAll();
    }

    // ---------- Books tab ----------

    private JPanel booksPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search (title, author, category):"));
        top.add(searchField);
        JButton clear = new JButton("Clear");
        top.add(clear);
        searchField.getDocument().addDocumentListener(new SimpleDocListener(this::refreshBooks));
        clear.addActionListener(e -> searchField.setText(""));

        JButton add = new JButton("Add Book");
        JButton edit = new JButton("Edit Selected");
        JButton delete = new JButton("Delete Selected");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(add);
        bottom.add(edit);
        bottom.add(delete);

        add.addActionListener(e -> bookDialog(null));
        edit.addActionListener(e -> {
            int row = booksTable.getSelectedRow();
            if (row < 0) { info("Select a book first."); return; }
            bookDialog(service.findBook((int) booksModel.getValueAt(row, 0)));
        });
        delete.addActionListener(e -> {
            int row = booksTable.getSelectedRow();
            if (row < 0) { info("Select a book first."); return; }
            if (JOptionPane.showConfirmDialog(this, "Delete this book?", "Confirm", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                run(() -> service.deleteBook((int) booksModel.getValueAt(row, 0)));
            }
        });

        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(booksTable), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private void bookDialog(Book existing) {
        JTextField title = new JTextField(existing == null ? "" : existing.getTitle(), 20);
        JTextField author = new JTextField(existing == null ? "" : existing.getAuthor(), 20);
        JTextField category = new JTextField(existing == null ? "" : existing.getCategory(), 20);
        JTextField copies = new JTextField(existing == null ? "1" : String.valueOf(existing.getTotalCopies()), 5);
        Object[] form = {"Title", title, "Author", author, "Category", category, "Total copies", copies};
        if (JOptionPane.showConfirmDialog(this, form, existing == null ? "Add Book" : "Edit Book",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        run(() -> {
            int n = parseInt(copies.getText(), "Copies");
            if (existing == null) service.addBook(title.getText(), author.getText(), category.getText(), n);
            else service.updateBook(existing.getId(), title.getText(), author.getText(), category.getText(), n);
        });
    }

    // ---------- Members tab ----------

    private JPanel membersPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JButton add = new JButton("Add Member");
        add.addActionListener(e -> {
            JTextField name = new JTextField(20);
            JTextField phone = new JTextField(15);
            Object[] form = {"Name", name, "Phone", phone};
            if (JOptionPane.showConfirmDialog(this, form, "Add Member", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                run(() -> service.addMember(name.getText(), phone.getText()));
            }
        });
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(add);
        panel.add(new JScrollPane(new JTable(membersModel)), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    // ---------- Issue / Return tab ----------

    private JPanel circulationPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JTextField bookId = new JTextField(5);
        JTextField memberId = new JTextField(5);
        JTextField days = new JTextField(String.valueOf(LibraryService.DEFAULT_LOAN_DAYS), 4);
        JButton issue = new JButton("Issue Book");
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Book ID"));
        top.add(bookId);
        top.add(new JLabel("Member ID"));
        top.add(memberId);
        top.add(new JLabel("Days"));
        top.add(days);
        top.add(issue);
        issue.addActionListener(e -> run(() -> {
            Loan loan = service.issueBook(parseInt(bookId.getText(), "Book ID"),
                    parseInt(memberId.getText(), "Member ID"), parseInt(days.getText(), "Days"));
            bookId.setText("");
            memberId.setText("");
            info("Book issued. Due date: " + loan.getDueDate());
        }));

        JButton ret = new JButton("Return Selected");
        ret.addActionListener(e -> {
            int row = loansTable.getSelectedRow();
            if (row < 0) { info("Select a loan first."); return; }
            run(() -> {
                Loan loan = service.returnBook((int) loansModel.getValueAt(row, 0));
                int fine = loan.fineAsOf(LocalDate.now());
                info(fine > 0 ? "Returned late. Fine: " + fine + " Tk" : "Returned on time. No fine.");
            });
        });
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(ret);

        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(loansTable), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    // ---------- Overdue tab ----------

    private JPanel overduePanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(new JLabel("Fine: " + Loan.FINE_PER_DAY + " Tk per day after the due date."), BorderLayout.NORTH);
        panel.add(new JScrollPane(new JTable(overdueModel)), BorderLayout.CENTER);
        return panel;
    }

    // ---------- refresh ----------

    private void refreshAll() {
        refreshBooks();
        membersModel.setRowCount(0);
        for (Member m : service.getMembers()) {
            membersModel.addRow(new Object[]{m.getId(), m.getName(), m.getPhone()});
        }
        LocalDate today = LocalDate.now();
        loansModel.setRowCount(0);
        for (Loan l : service.getActiveLoans()) {
            loansModel.addRow(new Object[]{l.getId(), bookName(l), memberName(l), l.getIssueDate(), l.getDueDate(),
                    l.isOverdue(today) ? "OVERDUE" : "On loan"});
        }
        overdueModel.setRowCount(0);
        for (Loan l : service.getOverdueLoans(today)) {
            overdueModel.addRow(new Object[]{l.getId(), bookName(l), memberName(l), l.getDueDate(),
                    java.time.temporal.ChronoUnit.DAYS.between(l.getDueDate(), today), l.fineAsOf(today)});
        }
    }

    private void refreshBooks() {
        booksModel.setRowCount(0);
        List<Book> found = service.searchBooks(searchField.getText());
        for (Book b : found) {
            booksModel.addRow(new Object[]{b.getId(), b.getTitle(), b.getAuthor(), b.getCategory(),
                    b.getTotalCopies(), b.getAvailableCopies()});
        }
    }

    private String bookName(Loan l) { return service.findBook(l.getBookId()).getTitle(); }
    private String memberName(Loan l) { return service.findMember(l.getMemberId()).getName(); }

    // ---------- helpers ----------

    /** Runs an action, shows any business-rule error in a dialog, then refreshes all tables. */
    private void run(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
        refreshAll();
    }

    private static int parseInt(String text, String label) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " must be a number.");
        }
    }

    private void info(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    private static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
    }
}
