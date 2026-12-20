package lab2client;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.UUID;

public class Lab2Client extends Frame {

    TextField tfHost = new TextField(20);
    Button btnConnect = new Button("Подключиться");
    TextField tfName = new TextField(20);
    TextField tfBalance = new TextField(20);
    TextField tfPool = new TextField(20);
    Choice chTo = new Choice();
    TextField tfAmount = new TextField(10);
    TextField tfPoolAmount = new TextField(10);
    Button btnDeposit = new Button("Положить на общий");
    Button btnWithdraw = new Button("Снять с общего");
    Button btnTransfer = new Button("Перевести");
    Button btnCheck = new Button("Проверить баланс");
    Label lbStatus = new Label("");
    String id = UUID.randomUUID().toString().substring(0, 8);
    String name = localName();
    String host = "";
    int lastAmount = 0;
    String lastTo = "";
    java.util.Timer timer = null;

    public Lab2Client() {
        super("Клиент");
        tfName.setEditable(false);
        tfBalance.setEditable(false);
        tfPool.setEditable(false);
        btnDeposit.setEnabled(false);
        btnWithdraw.setEnabled(false);
        btnTransfer.setEnabled(false);
        btnCheck.setEnabled(false);
        Panel top = new Panel(new GridLayout(9, 2, 5, 5));
        top.add(new Label("Адрес сервера:"));
        top.add(tfHost);
        top.add(new Label(""));
        top.add(btnConnect);
        top.add(new Label("Имя в сети:"));
        top.add(tfName);
        top.add(new Label("Баланс:"));
        top.add(tfBalance);
        top.add(new Label("Общий счёт:"));
        top.add(tfPool);
        top.add(new Label("Сумма для общего счёта:"));
        top.add(tfPoolAmount);
        top.add(btnDeposit);
        top.add(btnWithdraw);
        top.add(new Label("Кому перевести:"));
        top.add(chTo);
        top.add(new Label("Сумма перевода:"));
        top.add(tfAmount);
        Panel bottom = new Panel(new GridLayout(3, 1, 5, 5));
        bottom.add(lbStatus);
        bottom.add(btnTransfer);
        bottom.add(btnCheck);
        add(top, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        ActionListener connect = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                connect();
            }
        };
        btnConnect.addActionListener(connect);
        tfHost.addActionListener(connect);
        btnDeposit.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                poolOperation("DEPOSIT");
            }
        });
        btnWithdraw.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                poolOperation("WITHDRAW");
            }
        });
        btnTransfer.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                transfer();
            }
        });
        btnCheck.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                new clientThread(Lab2Client.this, host, "BALANCE " + id).start();
                new clientThread(Lab2Client.this, host, "POOL " + id).start();
                new clientThread(Lab2Client.this, host, "CLIENTS " + id).start();
            }
        });
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                System.exit(0);
            }
        });
        setSize(460, 560);
    }

    String localName() {
        try {
            return InetAddress.getLocalHost().getHostName().replace(' ', '_');
        } catch (Exception e) {
            String n = System.getenv("COMPUTERNAME");
            return n == null ? "client" : n.replace(' ', '_');
        }
    }

    void connect() {
        String h = tfHost.getText().trim();
        if (h.length() == 0) {
            lbStatus.setText("Введите адрес сервера");
            return;
        }
        btnConnect.setEnabled(false);
        lbStatus.setText("Подключение...");
        new clientThread(this, h, "HELLO " + id + " " + name).start();
    }

    void poolOperation(String cmd) {
        int amount;
        try {
            amount = Integer.parseInt(tfPoolAmount.getText().trim());
        } catch (NumberFormatException e) {
            lbStatus.setText("Введите сумму целым числом");
            return;
        }
        lastAmount = amount;
        btnDeposit.setEnabled(false);
        btnWithdraw.setEnabled(false);
        new clientThread(this, host, cmd + " " + id + " " + amount).start();
    }

    void transfer() {
        int amount;
        try {
            amount = Integer.parseInt(tfAmount.getText().trim());
        } catch (NumberFormatException e) {
            lbStatus.setText("Введите сумму целым числом");
            return;
        }
        String to = chTo.getSelectedItem();
        if (to == null) {
            lbStatus.setText("Нет других клиентов, нажмите «Проверить баланс»");
            return;
        }
        lastAmount = amount;
        lastTo = to;
        btnTransfer.setEnabled(false);
        new clientThread(this, host, "TRANSFER " + id + " " + amount + " " + to).start();
    }

    void startPing() {
        stopPing();
        timer = new java.util.Timer(true);
        timer.schedule(new java.util.TimerTask() {
            public void run() {
                new clientThread(Lab2Client.this, host, "PING " + id).start();
            }
        }, 10000, 10000);
    }

    void stopPing() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    void lost() {
        stopPing();
        btnDeposit.setEnabled(false);
        btnWithdraw.setEnabled(false);
        btnTransfer.setEnabled(false);
        btnCheck.setEnabled(false);
        chTo.removeAll();
        lbStatus.setText("Сервер вас отключил, подключитесь заново");
    }

    void fillClients(String list) {
        String prev = chTo.getSelectedItem();
        chTo.removeAll();
        if (list.length() > 0) {
            for (String n : list.split("\\|")) {
                chTo.add(n);
            }
        }
        if (prev != null) {
            for (int i = 0; i < chTo.getItemCount(); i++) {
                if (chTo.getItem(i).equals(prev)) {
                    chTo.select(i);
                }
            }
        }
    }

    void onReply(String cmd, String h, String reply, String error) {
        if (cmd.equals("HELLO")) {
            btnConnect.setEnabled(true);
        }
        if (cmd.equals("TRANSFER")) {
            btnTransfer.setEnabled(true);
        }
        if (cmd.equals("DEPOSIT") || cmd.equals("WITHDRAW")) {
            btnDeposit.setEnabled(true);
            btnWithdraw.setEnabled(true);
        }
        if (error != null) {
            lbStatus.setText(error);
            return;
        }
        if (reply == null) {
            lbStatus.setText("Пустой ответ сервера");
            return;
        }
        if (cmd.equals("HELLO")) {
            if (reply.startsWith("OK ")) {
                host = h;
                tfName.setText(name);
                tfBalance.setText(reply.substring(3));
                btnDeposit.setEnabled(true);
                btnWithdraw.setEnabled(true);
                btnTransfer.setEnabled(true);
                btnCheck.setEnabled(true);
                lbStatus.setText("Подключено к " + h);
                startPing();
                new clientThread(this, h, "POOL " + id).start();
                new clientThread(this, h, "CLIENTS " + id).start();
            } else if (reply.equals("FULL")) {
                lbStatus.setText("На сервере нет свободных мест");
            } else {
                lbStatus.setText("Сервер не узнал клиента, подключитесь заново");
            }
        } else if (reply.equals("UNKNOWN")) {
            lost();
        } else if (cmd.equals("BALANCE")) {
            if (reply.startsWith("OK ")) {
                tfBalance.setText(reply.substring(3));
                lbStatus.setText("Баланс обновлен");
            }
        } else if (cmd.equals("POOL")) {
            if (reply.startsWith("OK ")) {
                tfPool.setText(reply.substring(3));
            }
        } else if (cmd.equals("CLIENTS")) {
            if (reply.startsWith("OK ")) {
                fillClients(reply.substring(3));
            }
        } else if (cmd.equals("DEPOSIT") || cmd.equals("WITHDRAW")) {
            if (reply.startsWith("OK ")) {
                String[] v = reply.substring(3).split(" ");
                tfBalance.setText(v[0]);
                tfPool.setText(v[1]);
                if (cmd.equals("DEPOSIT")) {
                    lbStatus.setText("Положено на общий счёт: " + lastAmount);
                } else {
                    lbStatus.setText("Снято с общего счёта: " + lastAmount);
                }
            } else if (reply.startsWith("ERR ")) {
                lbStatus.setText(reply.substring(4));
            }
        } else if (cmd.equals("TRANSFER")) {
            if (reply.startsWith("OK ")) {
                tfBalance.setText(reply.substring(3));
                lbStatus.setText("Переведено " + lastAmount + ": " + lastTo);
            } else if (reply.startsWith("ERR ")) {
                lbStatus.setText(reply.substring(4));
            }
        }
    }

    public static void main(String args[]) {
        Lab2Client f = new Lab2Client();
        f.setVisible(true);
    }
}

class clientThread extends Thread {

    Lab2Client owner;
    String host;
    String request;

    public clientThread(Lab2Client owner, String host, String request) {
        this.owner = owner;
        this.host = host;
        this.request = request;
    }

    public void run() {
        String reply = null;
        String error = null;
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(host, 3001), 3000);
            s.setSoTimeout(3000);
            PrintStream ps = new PrintStream(s.getOutputStream(), true, "UTF-8");
            BufferedReader br = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
            ps.println(request);
            ps.flush();
            reply = br.readLine();
            s.close();
        } catch (Exception e) {
            error = "Нет связи с сервером: " + e;
        }
        final String cmd = request.split(" ")[0];
        final String r = reply;
        final String err = error;
        EventQueue.invokeLater(new Runnable() {
            public void run() {
                owner.onReply(cmd, host, r, err);
            }
        });
    }
}
