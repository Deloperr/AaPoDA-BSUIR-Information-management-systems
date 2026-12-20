import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class MyServlet extends HttpServlet {

    static final String URL = "jdbc:derby://localhost:1527/dictionary;create=true";
    static final String USER = "app";
    static final String PASSWORD = "app";

    static final String[][] WORDS = {
        {"кот", "cat"}, {"собака", "dog"}, {"дом", "house"}, {"книга", "book"},
        {"стол", "table"}, {"окно", "window"}, {"солнце", "sun"}, {"вода", "water"},
        {"друг", "friend"}, {"город", "city"}, {"машина", "car"}, {"компьютер", "computer"},
        {"сеть", "network"}, {"сервер", "server"}, {"клиент", "client"}, {"слово", "word"}
    };

    @Override
    public void init() throws ServletException {
        try {
            Class.forName("org.apache.derby.jdbc.ClientDriver");
            try (Connection con = DriverManager.getConnection(URL, USER, PASSWORD)) {
                try (ResultSet rs = con.getMetaData().getTables(null, null, "WORDS", null)) {
                    if (rs.next()) {
                        return;
                    }
                }
                try (Statement st = con.createStatement()) {
                    st.executeUpdate("CREATE TABLE WORDS (RUS VARCHAR(50), ENG VARCHAR(50))");
                }
                try (PreparedStatement ps = con.prepareStatement("INSERT INTO WORDS VALUES (?, ?)")) {
                    for (String[] w : WORDS) {
                        ps.setString(1, w[0]);
                        ps.setString(2, w[1]);
                        ps.executeUpdate();
                    }
                }
            }
        } catch (Exception e) {
            throw new ServletException("Ошибка подключения к базе данных. Запустите сервер Java DB", e);
        }
    }

    String translate(String word, boolean reverse) {
        String sql = reverse
                ? "SELECT RUS FROM WORDS WHERE ENG = ?"
                : "SELECT ENG FROM WORDS WHERE RUS = ?";
        try (Connection con = DriverManager.getConnection(URL, USER, PASSWORD);
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, word.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString(1);
                }
                return "слово не найдено";
            }
        } catch (SQLException e) {
            return "ошибка базы данных";
        }
    }

    protected void processRequest(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String rus_word = "" + request.getParameter("txt");
        if (rus_word.equals("null")) {
            rus_word = "";
        }
        boolean reverse = "en-ru".equals(request.getParameter("dir"));
        String trans = translate(rus_word, reverse);

        out.println("<html>");
        out.println("<head>");
        out.println("<title>Servlet MyServletStud</title>");
        out.println("</head>");
        out.println("<body bgcolor='#aaccff'>");
        out.println("<Font color='green' size='10'>Форма для работы со словарем</Font>");
        out.println("<br><br>");
        out.println("<form name='frm' method='Get' action='MyServlet'>");
        if (reverse) {
            out.println("<input type='hidden' name='dir' value='en-ru'/>");
            out.println("<Font color='blue' size='6'> Введите английское слово:</Font>");
        } else {
            out.println("<Font color='blue' size='6'> Введите русское слово:</Font>");
        }
        out.println("<Input type='Text' name='txt' value=\"" + escape(rus_word) + "\"/>");
        out.println("<br><br>");
        out.println("<Font color='blue' size='6'>Перевод: </Font><input type='text' name =\"trans\" value=\"" + escape(trans) + "\"/><br>");
        out.println("<h4>Кликни здесь для получения перевода :<Input type='submit' value='Перевести'/></h4>");
        out.println("</form>");
        out.println("<h4><a href='dictionary.html'>Назад к словарю</a></h4>");
        out.println("</body>");
        out.println("</html>");
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        processRequest(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        processRequest(request, response);
    }
}
