package library.ui;

import library.service.LibraryService;

import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {
    public LoginFrame(LibraryService service) {
        super("Library Management System - Login");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JTextField user = new JTextField(15);
        JPasswordField pass = new JPasswordField(15);
        JButton login = new JButton("Login");

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("Library Management System");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        form.add(title, c);
        c.gridwidth = 1;
        c.gridy = 1; form.add(new JLabel("Username"), c);
        c.gridx = 1; form.add(user, c);
        c.gridx = 0; c.gridy = 2; form.add(new JLabel("Password"), c);
        c.gridx = 1; form.add(pass, c);
        c.gridx = 1; c.gridy = 3; c.anchor = GridBagConstraints.EAST;
        form.add(login, c);

        Runnable attempt = () -> {
            if (service.login(user.getText().trim(), new String(pass.getPassword()))) {
                new MainFrame(service).setVisible(true);
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, "Wrong username or password.", "Login failed", JOptionPane.ERROR_MESSAGE);
                pass.setText("");
            }
        };
        login.addActionListener(e -> attempt.run());
        pass.addActionListener(e -> attempt.run());
        getRootPane().setDefaultButton(login);

        setContentPane(form);
        pack();
        setLocationRelativeTo(null);
    }
}
