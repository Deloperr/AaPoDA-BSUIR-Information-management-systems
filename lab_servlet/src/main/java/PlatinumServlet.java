import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class PlatinumServlet extends HttpServlet {

    static final String URL = "https://query1.finance.yahoo.com/v8/finance/chart/PL=F?interval=1d&range=1d";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        out.println("<html>");
        out.println("<head><title>Цена на платину</title></head>");
        out.println("<body style='font-family: Times New Roman, serif; margin: 30px'>");
        out.println("<h2>Цена на платину</h2>");
        try {
            String json = loadQuote();
            double price = number(json, "regularMarketPrice");
            double previous = number(json, "chartPreviousClose");
            double change = price - previous;
            long time = (long) number(json, "regularMarketTime");

            out.println("<h1>" + format(price) + " USD</h1>");
            out.println("<p>за тройскую унцию (31,1 г)</p>");
            out.println("<p>Изменение: " + format(change) + " USD ("
                    + format(change / previous * 100) + " %)</p>");
            out.println("<p>Биржа: " + MyServlet.escape(text(json, "fullExchangeName")) + "</p>");
            out.println("<p>Контракт: " + MyServlet.escape(text(json, "shortName")) + "</p>");
            out.println("<p>Время котировки: "
                    + new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date(time * 1000)) + "</p>");
        } catch (Exception e) {
            String message = e.getMessage() == null ? "нет связи с биржей" : e.getMessage();
            out.println("<p>Не удалось получить цену: " + MyServlet.escape(message) + "</p>");
        }
        out.println("</body>");
        out.println("</html>");
    }

    String loadQuote() throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(URL))
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "Mozilla/5.0")
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("сервер биржи ответил кодом " + response.statusCode());
        }
        return response.body();
    }

    double number(String json, String field) throws IOException {
        Matcher m = Pattern.compile("\"" + field + "\":(-?[0-9.]+)").matcher(json);
        if (!m.find()) {
            throw new IOException("в ответе биржи нет поля " + field);
        }
        return Double.parseDouble(m.group(1));
    }

    String text(String json, String field) throws IOException {
        Matcher m = Pattern.compile("\"" + field + "\":\"([^\"]*)\"").matcher(json);
        if (!m.find()) {
            throw new IOException("в ответе биржи нет поля " + field);
        }
        return m.group(1);
    }

    String format(double value) {
        return String.format(Locale.US, "%.2f", value);
    }
}
