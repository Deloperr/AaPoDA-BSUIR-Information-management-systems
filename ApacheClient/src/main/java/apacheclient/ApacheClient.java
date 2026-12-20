package apacheclient;

import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ApacheClient {

    static String url = "http://localhost:8090/lab_servlet/MyServlet";
    static String wordUrl = "http://localhost:8090/lab_servlet/WordServlet";
    static String platinumUrl = "http://localhost:8090/lab_servlet/PlatinumServlet";

    static JTextField txt = new JTextField(15);
    static JTextField trans = new JTextField(15);
    static JComboBox<String> dir = new JComboBox<>(new String[]{"русский → английский", "английский → русский"});
    static JLabel status = new JLabel(" ");

    public static void main(String[] args) throws Exception {
        JFrame frame = new JFrame("Клиент словаря");
        trans.setEditable(false);
        JButton btnTranslate = new JButton("Перевести");
        JButton btnWord = new JButton("Открыть документ Word");
        JButton btnPlatinum = new JButton("Цена на платину");

        JPanel panel = new JPanel(new GridLayout(5, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(new JLabel("Направление:"));
        panel.add(dir);
        panel.add(new JLabel("Слово:"));
        panel.add(txt);
        panel.add(new JLabel("Перевод:"));
        panel.add(trans);
        panel.add(btnTranslate);
        panel.add(btnWord);
        panel.add(btnPlatinum);
        panel.add(status);
        frame.add(panel);

        btnTranslate.addActionListener(e -> translate());
        txt.addActionListener(e -> translate());
        btnWord.addActionListener(e -> openWord());
        btnPlatinum.addActionListener(e -> showPlatinum());

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    static void translate() {
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            String request = url + "?txt=" + URLEncoder.encode(txt.getText(), "UTF-8");
            if (dir.getSelectedIndex() == 1) {
                request += "&dir=en-ru";
            }
            HttpGet httpGet = new HttpGet(request);
            HttpResponse response = client.execute(httpGet);
            String html = EntityUtils.toString(response.getEntity(), "UTF-8");
            Matcher m = Pattern.compile("name =\"trans\" value=\"([^\"]*)\"").matcher(html);
            trans.setText(m.find() ? m.group(1) : "");
            status.setText("Ответ сервера: " + response.getStatusLine().getStatusCode());
        } catch (Exception ex) {
            status.setText("Ошибка: " + ex.getMessage());
        }
    }

    static void showPlatinum() {
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpResponse response = client.execute(new HttpGet(platinumUrl));
            if (response.getStatusLine().getStatusCode() != 200) {
                showError("Ошибка сервера: " + response.getStatusLine().getStatusCode());
                return;
            }
            String html = EntityUtils.toString(response.getEntity(), "UTF-8");
            String text = html.replaceAll("<[^>]+>", "").replaceAll("\\s*\\n\\s*", "\n").trim();
            text = text.substring(text.indexOf('\n') + 1);
            JOptionPane.showMessageDialog(status, text, "Платина", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            showError("Нет связи с сервером: " + ex.getMessage());
        }
    }

    static void showError(String message) {
        JOptionPane.showMessageDialog(status, message, "Платина", JOptionPane.ERROR_MESSAGE);
    }

    static void openWord() {
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpResponse response = client.execute(new HttpGet(wordUrl));
            if (response.getStatusLine().getStatusCode() != 200) {
                status.setText("Ошибка сервера: " + response.getStatusLine().getStatusCode());
                return;
            }
            byte[] data = EntityUtils.toByteArray(response.getEntity());
            File file = File.createTempFile("document", ".docx");
            Files.write(file.toPath(), data);
            Desktop.getDesktop().open(file);
            status.setText("Документ открыт: " + data.length + " байт");
        } catch (Exception ex) {
            status.setText("Ошибка: " + ex.getMessage());
        }
    }
}
