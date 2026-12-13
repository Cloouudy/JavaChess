import javafx.application.Platform;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class NetworkManager {

    private volatile ServerSocket serverSocket;
    private volatile Socket socket;
    private volatile PrintWriter out;
    private volatile BufferedReader in;
    private ExecutorService sendExecutor;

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

    // spusteni serveru
    public void startHost(int port) {
        closeResources();
        manuallyClosed = false;
        initSendExecutor();

        Thread thread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket();
                serverSocket.setReuseAddress(true);
                serverSocket.bind(new InetSocketAddress(port));

                socket = serverSocket.accept(); // ceka na pripojeni soupere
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
        }, "Network-Host-Thread");
        thread.setDaemon(true);
        thread.start();
    }

    // pripojeni k serveru
    public void connectToHost(String ip, int port) {
        closeResources();
        manuallyClosed = false;
        initSendExecutor();

        Thread thread = new Thread(() -> {
            try {
                socket = new Socket();
                socket.connect(new InetSocketAddress(ip, port), 4000); // 4s cekani na odpoved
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
        }, "Network-Client-Thread");
        thread.setDaemon(true);
        thread.start();
    }

    private void initSendExecutor() {
        sendExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Network-Send-Thread");
            t.setDaemon(true);
            return t;
        });
    }

    private void setupStreams() throws IOException {
        // vypnuti Nagleho algoritmu pro hosta i klienta (okamzite odeslani paketu)
        socket.setTcpNoDelay(true);
        socket.setPerformancePreferences(0, 2, 1);

        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
    }

    // nekonecna smycka na pozadi pro prijem zprav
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
            if (!manuallyClosed) {
                System.out.println("Spojeni se souperem bylo preruseno.");
            }
        } finally {
            if (!manuallyClosed && onDisconnected != null) {
                Platform.runLater(onDisconnected);
            }
        }
    }

    // asynchronni odeslani tahu nebo prikazu (neblokuje JavaFX vlakno)
    public void sendMessage(String message) {
        PrintWriter writer = this.out;
        ExecutorService executor = this.sendExecutor;
        if (writer != null && executor != null && !executor.isShutdown()) {
            executor.execute(() -> {
                writer.println(message);
                writer.flush();
            });
        }
    }

    // bezpecne uzavreni spojeni
    public void close() {
        manuallyClosed = true;
        closeResources();
    }

    private void closeResources() {
        if (sendExecutor != null) {
            sendExecutor.shutdownNow();
            sendExecutor = null;
        }
        try {
            if (socket != null) {
                socket.close();
                socket = null;
            }
            if (serverSocket != null) {
                serverSocket.close();
                serverSocket = null;
            }
        } catch (IOException ignored) {
        }
    }
}