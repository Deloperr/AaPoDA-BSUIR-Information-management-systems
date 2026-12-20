package variant1client;

import java.io.*;
import java.net.*;
import java.util.Scanner;

public class Variant1Client {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("Введите IP сервера (Enter - 127.0.0.1):");
        String host = scanner.nextLine().trim();
        if (host.isEmpty()) {
            host = "127.0.0.1";
        }
        System.out.println("Сервер: " + host + ":3002");
        while (true) {
            System.out.println("Enter - запросить счёт, q - выход");
            if (scanner.nextLine().trim().equals("q")) {
                break;
            }
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, 3002), 3000);
                s.setSoTimeout(3000);
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
                System.out.println(in.readLine());
            } catch (Exception e) {
                System.out.println("Ошибка: " + e);
            }
        }
    }
}
