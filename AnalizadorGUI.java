import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.List;

public class AnalizadorGUI extends JFrame {
    private final JTextArea inputArea;
    private final JButton analizarButton;
    private final JTable tablaErrores;
    private final JTable tablaSimbolos;

    public AnalizadorGUI() {
        super("Analizador Semántico");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 600);
        setLocationRelativeTo(null);

        // Panel izquierda: entrada + botón
        JPanel leftPanel = new JPanel(new BorderLayout(8, 8));
        leftPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        inputArea = new JTextArea();
        inputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        JScrollPane inputScroll = new JScrollPane(inputArea);
        leftPanel.add(new JLabel("Código de entrada:"), BorderLayout.NORTH);
        leftPanel.add(inputScroll, BorderLayout.CENTER);

        analizarButton = new JButton("Analizar");
        leftPanel.add(analizarButton, BorderLayout.SOUTH);

        // Panel derecha: tablas en pestañas
        JTabbedPane tabs = new JTabbedPane();

        tablaErrores = new JTable(new DefaultTableModel(new Object[]{"Token", "Lexema", "Renglón", "Descripción"}, 0));
        JScrollPane erroresScroll = new JScrollPane(tablaErrores);
        tabs.addTab("Errores", erroresScroll);

        tablaSimbolos = new JTable(new DefaultTableModel(new Object[]{"Lexema", "Tipo de dato"}, 0));
        JScrollPane simbolosScroll = new JScrollPane(tablaSimbolos);
        tabs.addTab("Símbolos", simbolosScroll);

        // Layout principal
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, tabs);
        split.setDividerLocation(420);
        add(split);

        // Acción del botón
        analizarButton.addActionListener(this::onAnalizar);
    }

    private void onAnalizar(ActionEvent e) {
        String codigo = inputArea.getText();
        // Resetear y analizar
        AnalizadorSemantico.limpiarTablas();
        AnalizadorSemantico.analizar(codigo);

        // Poblar tabla de errores
        DefaultTableModel modeloErrores = (DefaultTableModel) tablaErrores.getModel();
        modeloErrores.setRowCount(0);
        List<String[]> errores = AnalizadorSemantico.getTablaErrores();
        for (String[] fila : errores) {
            modeloErrores.addRow(fila);
        }

        // Poblar tabla de símbolos
        DefaultTableModel modeloSimbolos = (DefaultTableModel) tablaSimbolos.getModel();
        modeloSimbolos.setRowCount(0);
        List<String[]> simbolos = AnalizadorSemantico.getTablaSimbolosComoFilas();
        for (String[] fila : simbolos) {
            modeloSimbolos.addRow(fila);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AnalizadorGUI().setVisible(true));
  }
}