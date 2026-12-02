package library;

import library.service.LibraryService;
import library.ui.LoginFrame;

import javax.swing.*;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        LibraryService service = new LibraryService(Path.of("data"));
        SwingUtilities.invokeLater(() -> new LoginFrame(service).setVisible(true));
    }
}
