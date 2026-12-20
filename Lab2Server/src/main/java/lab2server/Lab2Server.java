package lab2server;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;

public class Lab2Server extends Frame {

    TextField[] tfClient = new TextField[Account.MAX];
    Choice chFrom = new Choice();
    Choice chTo = new Choice();
    TextField tfAmount = new TextField(10);
    Button btnTransfer = new Button("Перевести");
    Label lbStatus = new Label("");
    TextArea taLog = new TextArea("", 8, 60, TextArea.SCROLLBARS_VERTICAL_ONLY);
    static final String LOG_FILE = "transactions.log";

    public Lab2Server() {
        super("Сервер: переводы между клиентами");
        setLayout(new BorderLayout());
        Panel top = new Panel(new GridLayout(Account.MAX + 4, 2, 5, 5));
        for (int i = 0; i < Account.MAX; i++) {
            tfClient[i] = new TextField(30);
            tfClient[i].setEditable(false);
            top.add(new Label("Клиент " + (i + 1) + ":"));
            top.add(tfClient[i]);
        }
        top.add(new Label("От кого:"));
        top.add(chFrom);
        top.add(new Label("Кому:"));
        top.add(chTo);
        top.add(new Label("Сумма:"));
        top.add(tfAmount);
        top.add(btnTransfer);
        top.add(lbStatus);
        add(top, BorderLayout.NORTH);
        taLog.setEditable(false);
        add(taLog, BorderLayout.CENTER);
        btnTransfer.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                transfer();
            }
        });
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                System.exit(0);
            }
        });
        setSize(650, 640);
        taLog.setText("Журнал сохраняется в файл: " + new File(LOG_FILE).getAbsolutePath() + "\n");
        log("Запуск сервера");
        refresh();
    }

    void transfer() {
        int amount;
        try {
            amount = Integer.parseInt(tfAmount.getText().trim());
        } catch (NumberFormatException e) {
            lbStatus.setText("Введите сумму целым числом");
            return;
        }
        int from = chFrom.getSelectedIndex();
        int to = chTo.getSelectedIndex();
        String error = Account.transfer(from, to, amount);
        if (error != null) {
            lbStatus.setText(error);
            return;
        }
        lbStatus.setText("Переведено " + amount + ": " + Account.name(from) + " -> " + Account.name(to));
        log("Перевод " + amount + ": " + Account.name(from) + " -> " + Account.name(to));
        refresh();
    }

    void log(String line) {
        String text = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date()) + " | " + line;
        taLog.append(text + "\n");
        try {
            PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(LOG_FILE, true), "UTF-8"));
            pw.println(text);
            pw.close();
        } catch (Exception e) {
            System.out.println("Ошибка записи журнала " + e);
        }
    }

    void refresh() {
        for (int i = 0; i < Account.MAX; i++) {
            tfClient[i].setText(Account.info(i));
        }
        int n = Account.clients();
        if (chFrom.getItemCount() != n) {
            int a = chFrom.getSelectedIndex();
            int b = chTo.getSelectedIndex();
            chFrom.removeAll();
            chTo.removeAll();
            for (int i = 0; i < n; i++) {
                chFrom.add(Account.name(i));
                chTo.add(Account.name(i));
            }
            if (a < 0) {
                a = 0;
            }
            if (b < 0 || b == a) {
                b = (a == 0) ? 1 : 0;
            }
            if (n > 0) {
                chFrom.select(a);
            }
            if (n > 1) {
                chTo.select(b);
            }
        }
    }

    public static void main(String args[]) {
        Lab2Server f = new Lab2Server();
        f.setVisible(true);
        new Account(f).start();
    }
}

class Account extends Thread {

    static final int MAX = 5;
    ServerSocket server;
    Lab2Server owner;
    static String[] ids = new String[MAX];
    static String[] names = new String[MAX];
    static String[] ips = new String[MAX];
    static int[] balances = {1000, 1000, 1000, 1000, 1000};
    static int count = 0;

    public Account(Lab2Server owner) {
        this.owner = owner;
    }

    static synchronized int clients() {
        return count;
    }

    static synchronized String name(int i) {
        return names[i];
    }

    static synchronized String info(int i) {
        if (i >= count) {
            return "ожидание подключения...";
        }
        return names[i] + " (" + ips[i] + "): " + balances[i];
    }

    static int indexOf(String id) {
        for (int i = 0; i < count; i++) {
            if (ids[i].equals(id)) {
                return i;
            }
        }
        return -1;
    }

    static boolean nameTaken(String n) {
        for (int i = 0; i < count; i++) {
            if (names[i].equals(n)) {
                return true;
            }
        }
        return false;
    }

    static String uniqueName(String name) {
        String result = name;
        int k = 2;
        while (nameTaken(result)) {
            result = name + " (" + k + ")";
            k++;
        }
        return result;
    }

    static synchronized String hello(String id, String name, String ip) {
        int i = indexOf(id);
        if (i < 0) {
            if (count == MAX) {
                return "FULL";
            }
            i = count;
            ids[i] = id;
            names[i] = uniqueName(name);
            ips[i] = ip;
            count++;
        }
        return "OK " + balances[i];
    }

    static synchronized String peers(String id) {
        int me = indexOf(id);
        if (me < 0) {
            return "UNKNOWN";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i != me) {
                if (sb.length() > 0) {
                    sb.append('|');
                }
                sb.append(names[i]);
            }
        }
        return "OK " + sb;
    }

    static synchronized int find(String id) {
        return indexOf(id);
    }

    static synchronized int findName(String n) {
        for (int i = 0; i < count; i++) {
            if (names[i].equals(n)) {
                return i;
            }
        }
        return -1;
    }

    static synchronized String balance(String id) {
        int i = indexOf(id);
        if (i < 0) {
            return "UNKNOWN";
        }
        return "OK " + balances[i];
    }

    static synchronized String transfer(int from, int to, int amount) {
        if (from < 0 || to < 0 || from >= count || to >= count) {
            return "Выберите обоих клиентов";
        }
        if (from == to) {
            return "Нельзя переводить самому себе";
        }
        if (amount <= 0) {
            return "Сумма должна быть больше нуля";
        }
        if (balances[from] < amount) {
            return "Недостаточно средств у отправителя";
        }
        balances[from] -= amount;
        balances[to] += amount;
        return null;
    }

    String clientTransfer(String id, String amountText, String toName) {
        int amount;
        try {
            amount = Integer.parseInt(amountText);
        } catch (NumberFormatException e) {
            return "ERR Сумма должна быть целым числом";
        }
        int from = find(id);
        if (from < 0) {
            return "UNKNOWN";
        }
        int to = findName(toName);
        if (to < 0) {
            return "ERR Получатель не найден";
        }
        String error = transfer(from, to, amount);
        if (error != null) {
            return "ERR " + error;
        }
        final String entry = "Перевод " + amount + ": " + name(from) + " -> " + name(to);
        EventQueue.invokeLater(new Runnable() {
            public void run() {
                owner.log(entry);
            }
        });
        return balance(id);
    }

    String handle(String line, String ip) {
        if (line == null) {
            return "ERROR";
        }
        String[] p = line.split(" ", 4);
        if (p[0].equals("HELLO") && p.length == 3) {
            return hello(p[1], p[2], ip);
        }
        if (p[0].equals("BALANCE") && p.length >= 2) {
            return balance(p[1]);
        }
        if (p[0].equals("CLIENTS") && p.length >= 2) {
            return peers(p[1]);
        }
        if (p[0].equals("TRANSFER") && p.length == 4) {
            return clientTransfer(p[1], p[2], p[3]);
        }
        return "ERROR";
    }

    public void run() {
        try {
            server = new ServerSocket(3001);
        } catch (Exception e) {
            System.out.println("Ошибка соединения+" + e);
            return;
        }
        while (true) {
            Socket s = null;
            try {
                s = server.accept();
            } catch (Exception e) {
                System.out.println("Ошибка" + e);
                continue;
            }
            try {
                s.setSoTimeout(3000);
                BufferedReader br = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
                PrintStream ps = new PrintStream(s.getOutputStream(), true, "UTF-8");
                String line = br.readLine();
                ps.println(handle(line, s.getInetAddress().getHostAddress()));
                ps.flush();
                s.close();
                EventQueue.invokeLater(new Runnable() {
                    public void run() {
                        owner.refresh();
                    }
                });
            } catch (Exception e) {
                System.out.println("Ошибка  " + e);
            }
        }
    }
}
