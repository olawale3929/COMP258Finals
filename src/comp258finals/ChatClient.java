package comp258finals;

import java.io.*;
import java.nio.file.Files; // used to read a whole file into a byte[]
import java.nio.file.Path; // a location of a file or folder on disk
import java.nio.file.Paths; // builds a Path from a text name such as "downloads"
import java.util.ArrayList;

/**
 * This class overrides some of the methods defined in the abstract superclass
 * in order to give more functionality to the client.
 */
public class ChatClient extends AbstractClient {
    //Instance variables **********************************************

    /**
     * The interface type variable. It allows the implementation of the display
     * method in the client.
     */
    ChatIF clientUI;
    private String userName;

    /**
     * The local folder where downloaded files are saved. It is created
     * automatically on the first download.
     */
    public static final String DOWNLOADS_FOLDER = "downloads";

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    //Constructors ****************************************************
    /**
     * Constructs an instance of the chat client.
     *
     * @param host The server to connect to.
     * @param port The port number to connect on.
     * @param clientUI The interface type variable.
     */
    public ChatClient(String host, int port, ChatIF clientUI)
            throws IOException {
        super(host, port); //Call the superclass constructor
        this.clientUI = clientUI;
        openConnection();
    }

    public ChatClient(String host, int port, ChatIF clientUI, String userName)
            throws IOException {
        super(host, port); //Call the superclass constructor
        this.clientUI = clientUI;
        setUserName(userName);
        openConnection();

        System.out.println("User Name: " + userName);
        Envelope env = new Envelope("login", userName, "");
        sendToServer(env);

    }

    //Instance methods ************************************************
    /**
     * This method handles all data that comes in from the server.
     *
     * @param msg The message from the server.
     */
    public void handleMessageFromServer(Object msg) {

        if (msg instanceof Envelope) {
            handleEvelopeFromServer(msg);
        } else {
            clientUI.display(msg.toString());
        }
    }

    public void handleEvelopeFromServer(Object msg) {
        Envelope env = (Envelope) msg;
        if (env.getCommand().equals("who")) {

            ArrayList<String> users = (ArrayList<String>) env.getArg2();
            System.out.println("count:" + users.size());
            for (int i = 0; i < users.size(); i++) {

                clientUI.display(users.get(i));
            }

        } else if (env.getCommand().equals("#ftplist")) {
            // the server's answer to #ftplist: arg2 holds the file names.
            // Hand them to the UI to show (the UI decides how to display them)
            ArrayList<String> fileNames = (ArrayList<String>) env.getArg2();
            clientUI.showFileList(fileNames);
        } else if (env.getCommand().equals("#ftpget")) {
            // the server's answer to #ftpget: arg1 = file name, arg2 = file contents
            saveDownloadedFile(env);
        }

    }

    /**
     * This method handles all data coming from the UI
     *
     * @param message The message from the UI.
     */
    public void handleMessageFromClientUI(String message) {

        if (message.charAt(0) == '#') {

            handleClientCommand(message);

        } else {
            try {
                sendToServer(message);
            } catch (IOException e) {
                clientUI.display("Could not send message to server.  Terminating client.......");
                quit();
            }
        }
    }

    /**
     * Uploads a file to the server.
     *
     * Reads the whole file into a byte[] and sends it inside an Envelope:
     * . The server rebuilds the file in its uploads folder.
     *
     */
    public void uploadFile(File file) throws IOException {
        // Convert the file into a byte array (the "Data" part of the Envelope)
        byte[] contents = Files.readAllBytes(file.toPath());

        // getName() gives only the file name, not the full path
        Envelope env = new Envelope("#ftpUpload", file.getName(), contents);
        sendToServer(env);
    }

    /**
     * Asks the server for a file from its uploads folder.
     *
     * Sends an Envelope: command = "#ftpget", arg1 = the file name. The file
     * itself comes back later and is saved by saveDownloadedFile.
     *
     * @param fileName The name of the file to download (as shown in the list).
     * @throws IOException if the server cannot be reached.
     */
    public void requestFile(String fileName) throws IOException {
        sendToServer(new Envelope("#ftpget", fileName));
    }

    /**
     * Saves a file the server sent back for #ftpget into the downloads folder.
     * A file with the same name as an existing download replaces it.
     *
     * @param env The Envelope from the server: arg1 = file name, arg2 = contents.
     */
    private void saveDownloadedFile(Envelope env) {
        // keep only the file name so the file always lands inside the downloads folder
        String fileName = new File(env.getArg1()).getName();
        byte[] contents = (byte[]) env.getArg2();

        try {
            Path downloadsFolder = Paths.get(DOWNLOADS_FOLDER);
            Files.createDirectories(downloadsFolder); // does nothing if it already exists
            Path savedFile = downloadsFolder.resolve(fileName);
            Files.write(savedFile, contents);

            // show the full path so the user can find the file
            clientUI.display("Downloaded " + fileName + " (" + contents.length + " bytes) to "
                    + savedFile.toAbsolutePath());
        } catch (IOException e) {
            clientUI.display("Could not save " + fileName + ": " + e.getMessage());
        }
    }

    /**
     * This method terminates the client.
     */
    public void quit() {
        try {
            closeConnection();
        } catch (IOException e) {
        }
        System.exit(0);
    }

    public void connectionClosed() {

        System.out.println("Connection closed");

    }

    public void handleClientCommand(String message) {

        if (message.equals("#quit")) {
            clientUI.display("Shutting Down Client");
            quit();

        } else if (message.equals("#logoff")) {
            clientUI.display("Disconnecting from server");
            try {
                closeConnection();
            } catch (IOException e) {
            };

        } else if (message.indexOf("#setHost") > 0) {

            if (isConnected()) {
                clientUI.display("Cannot change host while connected");
            } else {
                setHost(message.substring(8, message.length()));
            }

        } else if (message.indexOf("#setPort") > 0) {

            if (isConnected()) {
                clientUI.display("Cannot change port while connected");
            } else {
                setPort(Integer.parseInt(message.substring(8, message.length())));
            }

        } else if (message.equals("#login")) {

            if (isConnected()) {
                clientUI.display("already connected");
            } else {

                try {

                    openConnection();
                } catch (IOException e) {
                    clientUI.display("failed to connect to server.");
                }
            }
        } else {
            Envelope env = null;

            if (message.indexOf("#join") == 0) {
                String command = "join";
                String arg
                        = message.substring(message.indexOf(" "), message.length());
                arg = arg.trim();
                env = new Envelope(command, arg, "");
            } else if (message.indexOf("#pm") == 0) {
                String command = "pm";
                String args[] = message.split(" ");
                String arg1 = args[1];

                env = new Envelope();
                env.setCommand(command);
                env.setArg1(arg1);

                String arg2 = message.substring(message.indexOf(arg1) + arg1.length(), message.length());
                env.setArg2(arg2);
            } else if (message.indexOf("#yell") == 0) {
                String command = "yell";
                String arg1 = message.substring(message.indexOf(" "), message.length());
                arg1 = arg1.trim();
                env = new Envelope(command, arg1);
            } else if (message.indexOf("#who") == 0) {
                env = new Envelope();
                env.setCommand("who");
            } else if (message.indexOf("#ftplist") == 0) {
                // ask the server for the list of uploaded files (no extra data needed)
                env = new Envelope();
                env.setCommand("#ftplist");
            } else if (message.indexOf("#ftpget") == 0) {
                // usage: #ftpget <file name>
                if (message.indexOf(" ") < 0) {
                    clientUI.display("Usage: #ftpget <file name>");
                    return; // no file name, so there is nothing to send
                }
                String fileName = message.substring(message.indexOf(" ")).trim();
                env = new Envelope("#ftpget", fileName);
            }

            try {
                sendToServer(env);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    //Hook method implementations
    //These hooks are implemented from empty methods in the parent class
    @Override
    protected void connectionException(Exception exception) {
        System.out.println("The connection to the server has been lost. Please try again");
    }

}
//End of ChatClient class
