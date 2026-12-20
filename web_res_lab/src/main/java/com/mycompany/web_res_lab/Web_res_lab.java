package com.mycompany.web_res_lab;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import java.util.List;

public class Web_res_lab extends Frame implements ActionListener {

    private Button exitButton = new Button("Exit");
    private Button searchButton = new Button("Search");
    private TextArea inputArea = new TextArea();
    private TextArea resultArea = new TextArea();

    public Web_res_lab() {
        super("Поиск автора по названию книги");
        setLayout(null);
        setBackground(new Color(150, 200, 100));

        // Окно квадратное – 600x600
        setSize(600, 600);

        // Шрифт теперь курсивный (ITALIC) вместо PLAIN
        Font font = new Font("Segoe UI", Font.ITALIC, 14);

        // Метка
        Label label = new Label("Введите ключевые слова (через запятую):");
        label.setBounds(30, 40, 300, 25);
        label.setFont(font);
        add(label);

        // Поле ввода
        inputArea.setBounds(30, 80, 520, 80);
        inputArea.setFont(font);
        add(inputArea);

        // Поле результатов
        resultArea.setBounds(30, 180, 520, 250);
        resultArea.setEditable(false);
        resultArea.setFont(font);
        add(resultArea);

        // Кнопка Search
        searchButton.setBounds(200, 460, 100, 25);
        searchButton.addActionListener(this);
        searchButton.setFont(font);
        add(searchButton);

        // Кнопка Exit
        exitButton.setBounds(320, 460, 100, 25);
        exitButton.addActionListener(this);
        exitButton.setFont(font);
        add(exitButton);

        setLocationRelativeTo(null);
        setVisible(true);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent we) {
                System.exit(0);
            }
        });
    }

    @Override
    public void actionPerformed(ActionEvent ae) {
        if (ae.getSource() == exitButton) {
            System.exit(0);
        } else if (ae.getSource() == searchButton) {
            String input = inputArea.getText().trim();
            if (input.isEmpty()) {
                resultArea.setText("Пожалуйста, введите ключевые слова.");
                return;
            }

            String[] keywords = input.split(",");
            for (int i = 0; i < keywords.length; i++) {
                keywords[i] = keywords[i].trim().toLowerCase();
            }

            File folder = new File("src/main/java/source_txt");
            if (!folder.exists()) {
                resultArea.setText("Папка не найдена: " + folder.getAbsolutePath());
                return;
            }

            File[] files = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".txt"));
            if (files == null || files.length == 0) {
                resultArea.setText("В папке нет текстовых файлов.");
                return;
            }

            List<Result> results = new ArrayList<>();
            int maxCoincidence = 0;
            File bestFile = null;

            for (File file : files) {
                int coincidenceCount = countCoincidences(file, keywords);
                results.add(new Result(file.getName(), coincidenceCount));
                if (coincidenceCount > maxCoincidence) {
                    maxCoincidence = coincidenceCount;
                    bestFile = file;
                }
            }

            StringBuilder sb = new StringBuilder("Результаты поиска:\n");
            for (Result r : results) {
                sb.append(r.fileName).append(" : ").append(r.count).append("\n");
            }
            resultArea.setText(sb.toString());

            if (bestFile != null && maxCoincidence > 0) {
                try {
                    Desktop.getDesktop().browse(bestFile.toURI());
                    resultArea.append("\nОткрыт файл: " + bestFile.getName() + " (совпадений: " + maxCoincidence + ")");
                } catch (IOException e) {
                    resultArea.append("\nНе удалось открыть браузер: " + e.getMessage());
                }
            } else if (bestFile != null) {
                resultArea.append("\nСовпадений не найдено ни в одном файле.");
            }
        }
    }

    private int countCoincidences(File file, String[] keywords) {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), "UTF-8"))) {
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
            String text = content.toString().toLowerCase();
            for (String keyword : keywords) {
                if (text.contains(keyword)) {
                    count++;
                }
            }
        } catch (IOException e) {
            System.err.println("Ошибка чтения файла " + file.getName() + ": " + e.getMessage());
            return -1;
        }
        return count;
    }

    private static class Result {
        String fileName;
        int count;
        Result(String fileName, int count) {
            this.fileName = fileName;
            this.count = count;
        }
    }

    public static void main(String[] args) {
        new Web_res_lab();
    }
}