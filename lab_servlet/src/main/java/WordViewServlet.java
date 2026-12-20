import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

public class WordViewServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        out.println("<html>");
        out.println("<head><title>Документ Word</title></head>");
        out.println("<body style='font-family: Times New Roman, serif; margin: 30px'>");
        InputStream in = getServletContext().getResourceAsStream("/WEB-INF/document.docx");
        if (in == null) {
            out.println("<p>Документ не найден</p>");
        } else {
            try (in; XWPFDocument doc = new XWPFDocument(in)) {
                printElements(out, doc.getBodyElements(), new HashMap<>());
            } catch (Exception e) {
                out.println("<p>Ошибка чтения документа: " + MyServlet.escape("" + e.getMessage()) + "</p>");
            }
        }
        out.println("</body>");
        out.println("</html>");
    }

    void printElements(PrintWriter out, List<IBodyElement> elements, Map<String, Integer> counters) {
        for (IBodyElement element : elements) {
            if (element instanceof XWPFParagraph) {
                printParagraph(out, (XWPFParagraph) element, counters);
            } else if (element instanceof XWPFTable) {
                printTable(out, (XWPFTable) element, counters);
            }
        }
    }

    void printParagraph(PrintWriter out, XWPFParagraph p, Map<String, Integer> counters) {
        String tag = "p";
        String styleName = styleName(p);
        if (styleName.startsWith("heading")) {
            tag = "h" + styleName.replaceAll("\\D", "");
        } else if (styleName.equals("title")) {
            tag = "h1";
        }
        String style = "margin: 6px 0; text-align: " + align(p);
        String prefix = "";
        if (p.getNumID() != null) {
            style += "; margin-left: 30px";
            prefix = listPrefix(p, counters);
        }
        out.print("<" + tag + " style='" + style + "'>" + prefix);
        if (p.getRuns().isEmpty()) {
            out.print("&nbsp;");
        }
        for (XWPFRun run : p.getRuns()) {
            printRun(out, run);
        }
        out.println("</" + tag + ">");
    }

    String styleName(XWPFParagraph p) {
        if (p.getStyleID() == null || p.getDocument().getStyles() == null) {
            return "";
        }
        XWPFStyle style = p.getDocument().getStyles().getStyle(p.getStyleID());
        return style == null || style.getName() == null ? "" : style.getName().toLowerCase();
    }

    String align(XWPFParagraph p) {
        switch (p.getAlignment()) {
            case CENTER:
                return "center";
            case RIGHT:
                return "right";
            case BOTH:
                return "justify";
            default:
                return "left";
        }
    }

    String listPrefix(XWPFParagraph p, Map<String, Integer> counters) {
        if ("bullet".equals(p.getNumFmt())) {
            return "&bull; ";
        }
        String key = p.getNumID() + "/" + p.getNumIlvl();
        int number = counters.merge(key, 1, Integer::sum);
        return number + ". ";
    }

    void printRun(PrintWriter out, XWPFRun run) {
        StringBuilder style = new StringBuilder();
        if (run.isBold()) {
            style.append("font-weight: bold;");
        }
        if (run.isItalic()) {
            style.append("font-style: italic;");
        }
        if (run.getUnderline() != UnderlinePatterns.NONE) {
            style.append("text-decoration: underline;");
        }
        Double size = run.getFontSizeAsDouble();
        if (size != null) {
            style.append("font-size: ").append(size).append("pt;");
        }
        String color = run.getColor();
        if (color != null && !color.equals("auto")) {
            style.append("color: #").append(color).append(";");
        }
        String text = MyServlet.escape(run.text()).replace("\n", "<br>").replace("  ", "&nbsp; ");
        out.print("<span style='" + style + "'>" + text + "</span>");
        for (XWPFPicture picture : run.getEmbeddedPictures()) {
            printPicture(out, picture);
        }
    }

    void printPicture(PrintWriter out, XWPFPicture picture) {
        String type = picture.getPictureData().getPackagePart().getContentType();
        String data = Base64.getEncoder().encodeToString(picture.getPictureData().getData());
        out.print("<img style='max-width: 100%' width='" + (int) (picture.getWidth() * 4 / 3)
                + "' src='data:" + type + ";base64," + data + "'/>");
    }

    void printTable(PrintWriter out, XWPFTable table, Map<String, Integer> counters) {
        out.println("<table border='1' cellpadding='5' style='border-collapse: collapse; margin: 8px 0'>");
        for (XWPFTableRow row : table.getRows()) {
            out.println("<tr>");
            for (XWPFTableCell cell : row.getTableCells()) {
                out.print("<td valign='top'>");
                printElements(out, cell.getBodyElements(), counters);
                out.println("</td>");
            }
            out.println("</tr>");
        }
        out.println("</table>");
    }
}
