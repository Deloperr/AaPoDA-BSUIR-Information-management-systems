package lab2;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;

public class serv extends Frame {

    public serv() {
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) { 
                System.exit(0);
            }
        });
        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) { 
                new clientThread().start(); 
            }
        });
    }

    public static void main(String args[]) {
        serv f = new serv();
        f.setTitle("Сервер. Щёлкните мышью в окне");
        f.setSize(400, 400);
        f.setVisible(true);
        new Account().start();
    }
}

class Account extends Thread {

    ServerSocket server;
    String amountstring;
    static int amount = 200;

    public void run() {
        try {
            server = new ServerSocket(3001); 
        } catch (Exception e) {
            System.out.println("Ошибка соединения " + e);
            return;
        }
        while (true) {
            Socket s = null;
            try {
                s = server.accept();
            } catch (Exception e) {
                System.out.println("Ошибка " + e);
            }
            try {
                PrintStream ps = new PrintStream(s.getOutputStream());
                int amountcur = ((int) (Math.random() * 1000));
                if (Math.random() > 0.5) {
                    amount -= amountcur;
                } else {
                    amount += amountcur;
                }
                amountstring = Integer.toString(amount);
                ps.println("Account:" + amountstring);
                ps.flush();
                s.close();
            } catch (Exception e) {
                System.out.println("Ошибка " + e);
            }
        }
    }
}

class clientThread extends Thread {

    DataInputStream dis = null;
    Socket s = null;

    public clientThread() {
        try {
            s = new Socket("127.0.0.1", 3001);
            dis = new DataInputStream(s.getInputStream());
        } catch (Exception e) {
            System.out.println("Ошибка: " + e);
        }
    }

    public void run() {
        while (true) {
            try {
                sleep(100);
            } catch (Exception er) {
                System.out.println("Ошибка " + er);
            }
            try {
                String msg = dis.readLine();
                if (msg == null) {
                    break;
                }
                System.out.println(msg);
            } catch (Exception e) {
                System.out.println("Ошибка " + e);
                break;
            }
        }
    }
}
