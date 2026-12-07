import javafx.application.Platform;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.function.Consumer;

public class NetworkManager {

    private ServerSocket serverSocket;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Consumer<String> onMessageReceived;
    private Runnable onConnected;
    private Runnable onDisconnected;
    private Consumer<String> onError;
    private volatile boolean manuallyClosed = false;

    public void setOnMessageReceived(Consumer<String> onMessageReceived) {
        this.onMessageReceived = onMessageReceived;
    }

    public void setOnConnected(Runnable onConnected) {
        this.onConnected = onConnected;
    }

    public void setOnDisconnected(Runnable onDisconnected) {
        this.onDisconnected = onDisconnected;
    }

    public void setOnError(Consumer<String> onError) {
        this.onError = onError;
    }

    // Spusteni serveru (Host = Bily)
    public void startHost(int port) {
        manuallyClosed = false;
        Thread thread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                socket = serverSocket.accept(); // Ceka na pripojeni soupere
                setupStreams();
                if (onConnected != null) {
                    Platform.runLater(onConnected);
                }
                listenForMessages();
            } catch (IOException e) {
                if (!manuallyClosed && onError != null) {
                    Platform.runLater(() -> onError.accept("Chyba hostování (port " + port + " může být obsazený)."));
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    // Pripojeni k serveru (Klient = Cerny)
    public void connectToHost(String ip, int port) {
        manuallyClosed = false;
        Thread thread = new Thread(() -> {
            try {
                socket = new Socket();
                socket.connect(new InetSocketAddress(ip, port), 4000); // Max 4s cekani na odpoved
                setupStreams();
                if (onConnected != null) {
                    Platform.runLater(onConnected);
                }
                listenForMessages();
            } catch (IOException e) {
                if (!manuallyClosed && onError != null) {
                    Platform.runLater(() -> onError.accept("Nelze se připojit k " + ip + ":" + port + " (Host neběží)."));
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private void setupStreams() throws IOException {
        out = new PrintWriter(socket.getOutputStream(), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
    }

    // Nekonecna smycka na pozadi pro prijem zprav
    private void listenForMessages() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                String received = line;
                if (onMessageReceived != null) {
                    Platform.runLater(() -> onMessageReceived.accept(received));
                }
            }
        } catch (IOException e) {
            System.out.println("Spojeni se souperem bylo preruseno.");
        } finally {
            if (!manuallyClosed && onDisconnected != null) {
                Platform.runLater(onDisconnected);
            }
        }
    }

    // Odeslani tahu nebo prikazu
    public void sendMessage(String message) {
        if (out != null) {
            out.println(message);
        }
    }

    // Bezpecne uzavreni spojeni
    public void close() {
        manuallyClosed = true;
        try {
            if (socket != null) socket.close();
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) {
        }
    }
}