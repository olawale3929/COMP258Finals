package comp258finals;

import java.util.ArrayList;

/**
 * This interface implements the abstract method used to display objects onto
 * the client or server UIs.
 */
public interface ChatIF {

    //Method that when overridden is used to display objects onto a UI.
    public abstract void display(String message);

    // Shows the names of the files stored on the server. This is a default
    // method, so a UI that does nothing special still works:
    public default void showFileList(ArrayList<String> fileNames) {
        if (fileNames.isEmpty()) {
            display("No files on the server");
        }
        for (String name : fileNames) {
            display(name);
        }
    }
}
