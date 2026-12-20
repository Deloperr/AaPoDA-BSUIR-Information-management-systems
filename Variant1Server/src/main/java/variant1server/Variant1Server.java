package variant1server;

import java.io.*;
import java.net.*;
import java.util.Collections;

public class Variant1Server {

    static int amount = 200;

    public static void main(String[] args) {
        ServerSocket server;
        try {
            server = new ServerSocket(3002);
        } catch (Exception e) {
            System.out.println("Ошибка соединения " + e);
            return;
        }
        System.out.println("Сервер запущен, порт 3002");
        printAddresses();
        while (true) {
            try {
                Socket s = server.accept();
                String ip = s.getInetAddress().getHostAddress();
                PrintStream ps = new PrintStream(s.getOutputStream());
                int amountcur = (int) (Math.random() * 1000);
                if (Math.random() > 0.5) {
                    amount -= amountcur;
                } else {
                    amount += amountcur;
                }
                ps.println("Account:" + amount);
                ps.flush();
                System.out.println("Клиенту " + ip + " отправлено Account:" + amount);
                s.close();
            } catch (Exception e) {
                System.out.println("Ошибка " + e);
            }
        }
    }

    static void printAddresses() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual() || ni.isPointToPoint()) {
                    continue;
                }
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address) {
                        System.out.println("IP сервера: " + a.getHostAddress() + " (" + ni.getName() + ")");
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Не удалось определить IP " + e);
        }
    }
}
