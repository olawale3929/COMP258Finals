package comp258finals;

import javax.swing.*;
import java.awt.event.*;
import java.awt.*;
import java.io.File; // Represents the file the user picks in the file chooser
import java.io.IOException;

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
    private JButton openB = new JButton("Open");
    private JButton sendB = new JButton("Send");
    private JButton quitB = new JButton("Quit");
    private JTextField portTxF = new JTextField("5555");
    private JTextField hostTxF = new JTextField("127.0.0.1");
    private JTextField userTxF = new JTextField("        ");
    private JTextField messageTxF = new JTextField("");
    private JLabel portLB = new JLabel("Port: ", JLabel.RIGHT);
    private JLabel hostLB = new JLabel("Host: ", JLabel.RIGHT);
    private JLabel userLB = new JLabel("User Name: ", JLabel.RIGHT);
    private JLabel messageLB = new JLabel("Message: ", JLabel.RIGHT);
    private JTextArea messageList = new JTextArea();

    public GUIConsole(String host, int port) {
        super("Simple Chat GUI");

        setSize(300, 480); 
        setLayout(new BorderLayout(5, 5));

        JPanel bottom = new JPanel();

        add("Center", messageList);
        add("South", bottom);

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
                    display("You are already connected\n");
                } else {
                    String host = hostTxF.getText();
                    int port = Integer.parseInt(portTxF.getText());
                    String userName = userTxF.getText();
                    System.out.println("User Name as of OpenB:" + userName);

                    connectToServer(host, port, userName);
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

    }

    public void send(String message) {
        client.handleMessageFromClientUI(message);
    }

    public void display(String message) {
        messageList.insert(message + "\n", 0);
    }

    public void connectToServer(String host, int port, String userName) {
        try {
            System.out.println("User Name as of C2Server:" + userName);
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
