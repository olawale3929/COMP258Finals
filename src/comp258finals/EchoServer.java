package comp258finals;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;

public class EchoServer extends AbstractServer {
    //Class variables *************************************************

    /**
     * The default port to listen on.
     */
    final public static int DEFAULT_PORT = 5555;

    /**
     * The folder that holds uploaded files. It is created automatically on the first upload.
     */
    final public static String UPLOADS_FOLDER = "uploads";

    //Constructors ****************************************************
    /**
     * Constructs an instance of the echo server.
     *
     * @param port The port number to connect on.
     */
    public EchoServer(int port) {

        super(port);

        try {
            this.listen(); //Start listening for connections
        } catch (Exception ex) {
            System.out.println("ERROR - Could not listen for clients!");
        }

    }

    //Instance methods ************************************************
    /**
     * This method handles any messages received from the client.
     *
     * @param msg The message received from the client.
     * @param client The connection from which the message originated.
     */
    public void handleMessageFromClient(Object msg, ConnectionToClient client) {
        System.out.println("Message received: " + msg + " from " + client);

        if (msg instanceof Envelope) {

            Envelope env = (Envelope) msg;
            handleEnvelopeCommand(env, client);
        } else {
            this.sendToAllClientsInRoom(msg, client);
        }
    }

    public void handleEnvelopeCommand(Envelope env, ConnectionToClient client) {
        if (env.getCommand().equals("login")) {
            String userName = env.getArg1();
            userName = userName.trim();
            client.setInfo("userName", userName);
            client.setInfo("room", "lobby");
            this.sendToAllClients(userName + " has just joined.");
        } else if (env.getCommand().equals("join")) {
            client.setInfo("room", env.getArg1());
            this.sendDirectlyToClient("You are now in " + env.getArg1(), client);

        } else if (env.getCommand().equals("pm")) {
            String user = env.getArg1();
            String msg = env.getArg2().toString();

            msg = "From: " + client.getInfo("userName") + ":+" + msg;
            this.sendToAClient(msg, user);
        } else if (env.getCommand().equals("yell")) {
            this.sendToAllClients(client.getInfo("userName") + " yelled:" + env.getArg1());
        } else if (env.getCommand().equals("who")) {
            ArrayList<String> users = getUsers();
            env.setArg2(users);
            this.sendDirectlyToClient(env, client);

        } else if (env.getCommand().equals("#ftpUpload")) {
            // a client is uploading a file
            saveUploadedFile(env, client);
        } else if (env.getCommand().equals("#ftplist")) {
            // a client wants the names of the files in the uploads folder
            sendFileList(client);
        } else if (env.getCommand().equals("#ftpget")) {
            // a client wants to download one file from the uploads folder
            sendRequestedFile(env, client);
        }
    }

    /**
     * Handles the #ftpUpload command.
     *
     * arg1 = file name, arg2 = file contents . Rebuilds the file inside
     * the uploads folder, then replies to the uploader with the result. An
     * upload with the same name as an existing file replaces it.
     *
     *   */
    private void saveUploadedFile(Envelope env, ConnectionToClient client) {
        // Keep only the last part of the name so a client cannot write outside
        // the uploads folder 
        String fileName = "";
        if (env.getArg1() != null) {
            fileName = new File(env.getArg1()).getName();
        }

        if (fileName.isEmpty() || fileName.equals(".") || fileName.equals("..")) {
            sendDirectlyToClient("Upload failed: invalid file name", client);
        } else if (!(env.getArg2() instanceof byte[])) {
            // The Data part must be the file contents as a byte array
            sendDirectlyToClient("Upload failed: no file data received", client);
        } else {
            byte[] contents = (byte[]) env.getArg2();
            try {
                Path uploadsFolder = Paths.get(UPLOADS_FOLDER);
                Files.createDirectories(uploadsFolder); // does nothing if it already exists
                Files.write(uploadsFolder.resolve(fileName), contents);

                System.out.println("Saved upload: " + fileName + " (" + contents.length + " bytes)");
                sendDirectlyToClient("Upload complete: " + fileName + " (" + contents.length + " bytes)", client);
            } catch (IOException e) {
                sendDirectlyToClient("Upload failed: " + e.getMessage(), client);
            }
        }
    }

    /**
     * Handles the #ftplist command.
     *
     * Collects the names of the files in the uploads folder and sends them back
     * to the client that asked, in an Envelope:
     
     * */
    private void sendFileList(ConnectionToClient client) {
        ArrayList<String> fileNames = new ArrayList<>();

        // listFiles() returns null when the folder does not exist yet  so that case just gives an empty list
        File[] files = new File(UPLOADS_FOLDER).listFiles();
        if (files != null) {
            for (File file : files) {
                // skip sub-folders; only real files can be downloaded later
                if (file.isFile()) {
                    fileNames.add(file.getName());
                }
            }
        }

        // the operating system does not promise any order, so sort for a stable list
        fileNames.sort(String.CASE_INSENSITIVE_ORDER);

        sendDirectlyToClient(new Envelope("#ftplist", null, fileNames), client);
    }

    /**
     * Handles the #ftpget command.
     *
     * arg1 = the name of the file the client wants. Reads that file from the
     * uploads folder and sends it back in an Envelope: command = "#ftpget",
     * arg1 = file name, arg2 = file contents (byte[]). 
     *
     * @param env The Envelope sent by the client.
     * @param client The client that asked for the file .
     */
    private void sendRequestedFile(Envelope env, ConnectionToClient client) {
        // Keep only the last part of the name so a client cannot read files
        // outside the uploads folder 
        String fileName = "";
        if (env.getArg1() != null) {
            fileName = new File(env.getArg1()).getName();
        }

        // isFile() is false for a missing file, a folder, and for the names
        File file = new File(UPLOADS_FOLDER, fileName);
        if (!file.isFile()) {
            sendDirectlyToClient("Download failed: file not found on the server", client);
        } else {
            try {
                byte[] contents = Files.readAllBytes(file.toPath());

                System.out.println("Sending download: " + fileName + " (" + contents.length + " bytes)");
                sendDirectlyToClient(new Envelope("#ftpget", fileName, contents), client);
            } catch (IOException e) {
                sendDirectlyToClient("Download failed: " + e.getMessage(), client);
            }
        }
    }

    public void sendDirectlyToClient(Object message, ConnectionToClient client) {
        try {
            client.sendToClient(message);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public ArrayList<String> getUsers() {

        ArrayList<String> users = new ArrayList<>();
        Thread[] clientThreadList = getClientConnections();

        for (int i = 0; i < clientThreadList.length; i++) {

            ConnectionToClient c2c = (ConnectionToClient) clientThreadList[i];
            String user = c2c.getInfo("userName").toString();
            users.add(user);

        }
        return users;
    }

    public void sendToAClient(Object msg, String user) {
        Thread[] clientThreadList = getClientConnections();

        for (int i = 0; i < clientThreadList.length; i++) {
            try {
                ConnectionToClient target = (ConnectionToClient) clientThreadList[i];
                String thisUser = target.getInfo("userName").toString();
                if (thisUser.equals(user)) {
                    target.sendToClient(msg);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }

    public void sendToAllClientsInRoom(Object msg, ConnectionToClient client) {
        Thread[] clientThreadList = getClientConnections();
        String room = client.getInfo("room").toString();

        for (int i = 0; i < clientThreadList.length; i++) {
            try {
                ConnectionToClient target = (ConnectionToClient) clientThreadList[i];
                String targetRoom = target.getInfo("room").toString();
                if (targetRoom.equals(room)) {
                    target.sendToClient(msg);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }

    /**
     * This method overrides the one in the superclass. Called when the server
     * starts listening for connections.
     */
    @Override
    protected void serverStarted() {
        System.out.println("Server listening for connections on port " + getPort());
    }

    /**
     * This method overrides the one in the superclass. Called when the server
     * stops listening for connections.
     */
    protected void serverStopped() {
        System.out.println("Server has stopped listening for connections.");
    }

    //Class methods ***************************************************
    /**
     * This method is responsible for the creation of the server instance (there
     * is no UI in this phase).
     *
     * @param args[0] The port number to listen on. Defaults to 5555 if no
     * argument is entered.
     */
    public static void main(String[] args) {
        int port = 0; //Port to listen on

        port = DEFAULT_PORT; //Set port to 5555

        EchoServer sv = new EchoServer(port);

        try {
            sv.listen(); //Start listening for connections
        } catch (Exception ex) {
            System.out.println("ERROR - Could not listen for clients!");
        }

    }

    protected void clientConnected(ConnectionToClient client) {

        System.out.println("<Client Connected:" + client + ">");

    }

    protected void clientDisconnected(ConnectionToClient client) {

        System.out.println("<Client disconected:" + client + ">");

    }

    synchronized protected void clientException(
            ConnectionToClient client, Throwable exception) {

        System.out.println("<Client disconected:" + client + " was removed from session>");
    }

}
//End of EchoServer class
