import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class BookDAO {
    private Connection conn;

    public BookDAO() throws SQLException {
        conn = DatabaseConnection.getConnection();
    }

    public Connection getConnection() {
        return conn;
    }

    public void addBook(Book book) throws SQLException {
        String sql = "INSERT INTO books (bookId, title, author, ISBN, isBorrowed) VALUES (?, ?, ?, ?, ?)";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, book.getBookId());
        pstmt.setString(2, book.getTitle());
        pstmt.setString(3, book.getAuthor());
        pstmt.setString(4, book.getISBN());
        pstmt.setBoolean(5, book.isBorrowed());
        pstmt.executeUpdate();
        pstmt.close();
    }

    public List<Book> getAllBooks() throws SQLException {
        List<Book> books = new ArrayList<>();
        String sql = "SELECT * FROM books";
        Statement stmt = conn.createStatement();
        ResultSet rs = stmt.executeQuery(sql);
        while (rs.next()) {
            Book book = new Book(rs.getString("bookId"), rs.getString("title"), rs.getString("author"), rs.getString("ISBN"));
            book.setBorrowed(rs.getBoolean("isBorrowed"));
            books.add(book);
        }
        rs.close();
        stmt.close();
        return books;
    }

    public void borrowBook(String bookId, String patronId) throws SQLException {
        conn.setAutoCommit(false);
        try {
            // Only succeeds if the book exists and is not already borrowed.
            String sql = "UPDATE books SET isBorrowed = TRUE WHERE bookId = ? AND isBorrowed = FALSE";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, bookId);
                if (pstmt.executeUpdate() != 1) {
                    throw new SQLException("Book not found or already borrowed: " + bookId);
                }
            }

            sql = "INSERT INTO borrowed_books (bookId, patronId, borrowDate, dueDate) VALUES (?, ?, NOW(), DATE_ADD(NOW(), INTERVAL 14 DAY))";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, bookId);
                pstmt.setString(2, patronId);
                pstmt.executeUpdate();
            }
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    public void returnBook(String bookId, String patronId) throws SQLException {
        conn.setAutoCommit(false);
        try {
            // Only succeeds if this patron really has this book.
            String sql = "DELETE FROM borrowed_books WHERE bookId = ? AND patronId = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, bookId);
                pstmt.setString(2, patronId);
                if (pstmt.executeUpdate() != 1) {
                    throw new SQLException("No loan found for book " + bookId + " and patron " + patronId);
                }
            }

            sql = "UPDATE books SET isBorrowed = FALSE WHERE bookId = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, bookId);
                pstmt.executeUpdate();
            }
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    public void addBooks(List<Book> books) throws SQLException {
        for (Book book : books) {
            addBook(book);
        }
    }
}