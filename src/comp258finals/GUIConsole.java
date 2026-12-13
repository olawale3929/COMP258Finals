package comp258finals;

import javax.swing.*;
import java.awt.event.*;
import java.awt.*;
import java.io.File; // Represents the file the user picks in the file chooser
import java.io.IOException;
import java.util.ArrayList;

public class GUIConsole extends JFrame implements ChatIF {

    ChatClient client;

    // The file the user picked with Browse.
    private File selectedFile;

    private JButton closeB = new JButton("Close");
    //  opens a JFileChooser so the user can pick a file to upload
    private JButton browseB = new JButton("Browse");
    // sends the selected file to the server
    private JButton uploadB = new JButton("Upload");
    // shows the name of the selected file 
    private JLabel fileLB = new JLabel("No file selected");
    // caption for fileLB so the row reads Filename
    private JLabel fileTitleLB = new JLabel("File: ", JLabel.RIGHT);
    // asks the server for the names of the files it has stored
    private JButton listB = new JButton("List Files");
    // holds the names shown in fileList (a JList reads its items from a model)
    private DefaultListModel<String> fileListModel = new DefaultListModel<>();
    // the clickable list of files on the server
    private JList<String> fileList = new JList<>(fileListModel);
    // downloads the file that is selected in fileList
    private JButton downloadB = new JButton("Download");
    private JButton openB = new JButton("Open");
    private JButton sendB = new JButton("Send");
    private JButton quitB = new JButton("Quit");
    private JTextField portTxF = new JTextField("5555");
    private JTextField hostTxF = new JTextField("127.0.0.1");
    private JTextField userTxF = new JTextField("guest"); // starts with a name so the field is never blank
    private JTextField messageTxF = new JTextField("");
    private JLabel portLB = new JLabel("Port: ", JLabel.RIGHT);
    private JLabel hostLB = new JLabel("Host: ", JLabel.RIGHT);
    private JLabel userLB = new JLabel("User Name: ", JLabel.RIGHT);
    private JLabel messageLB = new JLabel("Message: ", JLabel.RIGHT);
    private JTextArea messageList = new JTextArea();

    public GUIConsole(String host, int port) {
        super("File Transfer Chat"); // window title (was "Simple Chat GUI")

        setSize(480, 480); // wide enough for the file list on the right
        setLayout(new BorderLayout(5, 5));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // clicking the window's X ends the program

        JPanel bottom = new JPanel();
        // one soft background color for the control panels (the only color used)
        Color panelColor = new Color(230, 240, 250);
        bottom.setBackground(panelColor);

        // The chat area: read-only, wraps long lines, and scrolls when it fills up
        messageList.setEditable(false);
        messageList.setLineWrap(true);
        messageList.setWrapStyleWord(true);
        messageList.setFont(new Font("SansSerif", Font.PLAIN, 14));
        add("Center", new JScrollPane(messageList));
        add("South", bottom);

        // Right side: the List Files and Download buttons on top, the server's files below them
        fileList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); // one file at a time
        JPanel filesPanel = new JPanel(new BorderLayout(5, 5));
        filesPanel.setBackground(panelColor);
        filesPanel.setBorder(BorderFactory.createTitledBorder("Server Files")); // labels the panel
        JPanel fileButtons = new JPanel(new GridLayout(2, 1, 5, 5)); // the two buttons stacked
        fileButtons.setBackground(panelColor);
        fileButtons.add(listB);
        fileButtons.add(downloadB);
        filesPanel.add("North", fileButtons);
        filesPanel.add("Center", new JScrollPane(fileList)); // scrolls when there are many files
        filesPanel.setPreferredSize(new Dimension(170, 0)); // fixed width; height follows the window
        add("East", filesPanel);

        // rows 7 and 8 were added for the file transfer controls
        bottom.setLayout(new GridLayout(8, 2, 5, 5));
        bottom.add(hostLB);
        bottom.add(hostTxF);
        bottom.add(portLB);
        bottom.add(portTxF);

        bottom.add(userLB);
        bottom.add(userTxF);

        bottom.add(messageLB);
        bottom.add(messageTxF);
        bottom.add(openB);
        bottom.add(sendB);
        bottom.add(closeB);
        bottom.add(quitB);
        // Row 7 Browse button on the left, Upload button on the right
        bottom.add(browseB);
        bottom.add(uploadB);
        // Row 8  caption on the left, selected file name on the right
        bottom.add(fileTitleLB);
        bottom.add(fileLB);
        setVisible(true);

        //All event handlers here
        sendB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                send(messageTxF.getText());
            }
        });

        //All event handlers here
        openB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (client != null && client.isConnected()) {
                    display("You are already connected");
                } else {
                    String host = hostTxF.getText();
                    int port = Integer.parseInt(portTxF.getText());
                    // trim() removes any spaces typed before or after the name
                    String userName = userTxF.getText().trim();

                    connectToServer(host, port, userName);
                }
            }
        });

        // Close: disconnect from the server but keep the window open (click Open to reconnect)
        closeB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (client == null || !client.isConnected()) {
                    display("You are not connected");
                } else {
                    // ChatClient closes the connection and displays a notice
                    client.handleMessageFromClientUI("#logoff");
                }
            }
        });

        // Quit: disconnect (if connected) and end the program
        quitB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (client != null) {
                    client.quit(); // closes the connection, then ends the program
                } else {
                    System.exit(0); // never connected, so just end the program
                }
            }
        });

        //  let the user pick a file and remember it for the upload step
        browseB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                JFileChooser chooser = new JFileChooser();
                // Shows the dialog and waits; 
                int result = chooser.showOpenDialog(GUIConsole.this);
                // Only update when the user clicked Open 
                
                if (result == JFileChooser.APPROVE_OPTION) {
                    selectedFile = chooser.getSelectedFile();
                    fileLB.setText(selectedFile.getName());
                    display("Selected file: " + selectedFile.getName());
                }
            }
        });

        // Upload: send the file chosen with Browse to the server
        uploadB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (selectedFile == null) {
                    // Nothing chosen yet
                    display("Please choose a file with Browse first");
                } else if (client == null || !client.isConnected()) {
                    // The upload travels over the connection made by the Open button
                    display("You are not connected. Click Open first");
                } else {
                    try {
                        // ChatClient reads the file and sends the Upload Envelope.
                        
                        client.uploadFile(selectedFile);
                        display("Uploading " + selectedFile.getName() + "...");
                    } catch (IOException ex) {
                        display("Could not upload file: " + ex.getMessage());
                    }
                }
            }
        });

        // List Files ask the server which files it has
        listB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (client == null || !client.isConnected()) {
                    display("You are not connected. Click Open first");
                } else {
                    // Same path as typing #ftplist. The answer arrives later and
                    // ChatClient passes it to showFileList() below.
                    client.handleMessageFromClientUI("#ftplist");
                }
            }
        });

        // Download: ask the server for the file selected in the list
        downloadB.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                // null when nothing in the list is selected
                String fileName = fileList.getSelectedValue();
                if (fileName == null) {
                    display("Please select a file in the list first (click List Files)");
                } else if (client == null || !client.isConnected()) {
                    display("You are not connected. Click Open first");
                } else {
                    try {
                        // The file arrives later; ChatClient saves it in the downloads folder
                        // and displays where it went.
                        client.requestFile(fileName);
                        display("Requesting " + fileName + "...");
                    } catch (IOException ex) {
                        display("Could not request file: " + ex.getMessage());
                    }
                }
            }
        });

    }

    public void send(String message) {
        client.handleMessageFromClientUI(message);
    }

    public void display(String message) {
        // Add the message at the bottom (newest last) and scroll down to it. Swing
        // components should be changed on the Swing thread, and display() is also
        // called from the connection's reader thread, so hand the work over to it.
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                messageList.append(message + "\n");
                messageList.setCaretPosition(messageList.getDocument().getLength());
            }
        });
    }

    // Called by ChatClient when the server's file list arrives. Replaces what is
    // shown in the list on the right of the window.
    @Override
    public void showFileList(ArrayList<String> fileNames) {
        // This runs on the connection's reader thread, but Swing components should
        // only be changed on the Swing thread, so hand the update over to it
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                fileListModel.clear();
                for (String name : fileNames) {
                    fileListModel.addElement(name);
                }
            }
        });
        display("File list updated: " + fileNames.size() + " file(s) on the server");
    }

    public void connectToServer(String host, int port, String userName) {
        try {
            client = new ChatClient(host, port, this, userName);
        } catch (IOException exception) {
            System.out.println("Error: Can't setup connection!!!!"
                    + " Terminating client.");
            System.exit(1);
        }
    }

    
    public static void main(String[] args) {
        GUIConsole gui = new GUIConsole("127.0.0.1", 5555);
    }
}
