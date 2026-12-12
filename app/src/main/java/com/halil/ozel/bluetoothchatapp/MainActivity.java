package com.halil.ozel.bluetoothchatapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A minimal two-phone chat over Bluetooth Classic (RFCOMM).
 *
 * <p>How it works: both phones must be paired in the system Bluetooth settings first.
 * One phone taps <b>Listen</b> and waits as the server. The other taps <b>Devices</b>,
 * picks the first phone from the paired list and connects as the client. After that,
 * both sides can send text.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "BluetoothChat";

    static final int STATE_LISTENING = 1;
    static final int STATE_CONNECTING = 2;
    static final int STATE_CONNECTED = 3;
    static final int STATE_CONNECTION_FAILED = 4;
    static final int STATE_MESSAGE_RECEIVED = 5;
    static final int STATE_DISCONNECTED = 6;

    private static final String APP_NAME = "BluetoothChatApp";

    // Both phones must use the same UUID so the client finds the server's service record.
    private static final UUID MY_UUID = UUID.fromString("318c6089-985c-4773-b7ca-4c6130e4209e");

    private Button listen;
    private Button send;
    private Button listDevices;
    private ListView listView;
    private TextView messageBox;
    private TextView status;
    private EditText writeMessage;

    private BluetoothAdapter bluetoothAdapter;
    private final List<BluetoothDevice> pairedDevices = new ArrayList<>();

    private ServerThread serverThread;
    private ClientThread clientThread;
    private volatile SendReceive sendReceive;
    private volatile String remoteName = "";

    private final ExecutorService writeExecutor = Executors.newSingleThreadExecutor();

    /** The action to run once the Bluetooth permission is granted and Bluetooth is on. */
    private Runnable pendingAction;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    runWhenBluetoothReady(pendingAction);
                } else {
                    pendingAction = null;
                    toast(R.string.bluetooth_permission_denied);
                }
            });

    private final ActivityResultLauncher<Intent> enableBluetoothLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (bluetoothAdapter != null && bluetoothAdapter.isEnabled()) {
                    Runnable action = pendingAction;
                    pendingAction = null;
                    if (action != null) action.run();
                } else {
                    pendingAction = null;
                    toast(R.string.bluetooth_off);
                }
            });

    private final Handler handler = new Handler(Looper.getMainLooper(), this::handleStateMessage);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        listen = findViewById(R.id.listen);
        send = findViewById(R.id.send);
        listDevices = findViewById(R.id.listDevices);
        listView = findViewById(R.id.listview);
        status = findViewById(R.id.status);
        messageBox = findViewById(R.id.msg);
        writeMessage = findViewById(R.id.writemsg);

        messageBox.setMovementMethod(new ScrollingMovementMethod());

        BluetoothManager manager = ContextCompat.getSystemService(this, BluetoothManager.class);
        bluetoothAdapter = manager != null ? manager.getAdapter() : null;

        if (bluetoothAdapter == null) {
            status.setText(R.string.bluetooth_not_supported);
            listen.setEnabled(false);
            listDevices.setEnabled(false);
            send.setEnabled(false);
            return;
        }

        // All listeners are set once here. Previously Listen, Send and the device list
        // only worked after "Devices" had been pressed with the permission already granted.
        listDevices.setOnClickListener(v -> runWhenBluetoothReady(this::showPairedDevices));
        listen.setOnClickListener(v -> runWhenBluetoothReady(this::startServer));
        listView.setOnItemClickListener((parent, view, position, id) ->
                runWhenBluetoothReady(() -> connectTo(pairedDevices.get(position))));
        send.setOnClickListener(v -> sendMessage());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopConnections();
        writeExecutor.shutdownNow();
    }

    // region Permission and Bluetooth state

    private boolean hasConnectPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // BLUETOOTH / BLUETOOTH_ADMIN are install-time permissions before Android 12.
            return true;
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Runs {@code action} after making sure the runtime permission is granted (Android 12+)
     * and Bluetooth is switched on, asking the user for each one when needed.
     */
    private void runWhenBluetoothReady(Runnable action) {
        if (action == null) return;
        pendingAction = action;

        if (!hasConnectPermission()) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT);
            return;
        }
        if (!bluetoothAdapter.isEnabled()) {
            enableBluetoothLauncher.launch(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
            return;
        }
        pendingAction = null;
        action.run();
    }

    // endregion

    // region Actions

    @SuppressLint("MissingPermission") // Checked in runWhenBluetoothReady.
    private void showPairedDevices() {
        Set<BluetoothDevice> bonded = bluetoothAdapter.getBondedDevices();
        pairedDevices.clear();
        pairedDevices.addAll(bonded);

        List<String> names = new ArrayList<>();
        for (BluetoothDevice device : pairedDevices) {
            String name = device.getName();
            names.add(name != null ? name : device.getAddress());
        }
        listView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));

        if (pairedDevices.isEmpty()) {
            toast(R.string.no_paired_devices);
        }
    }

    private void startServer() {
        stopConnections();
        serverThread = new ServerThread();
        serverThread.start();
    }

    private void connectTo(BluetoothDevice device) {
        stopConnections();
        status.setText(R.string.connecting);
        clientThread = new ClientThread(device);
        clientThread.start();
    }

    private void sendMessage() {
        SendReceive connection = sendReceive;
        String text = writeMessage.getText().toString().trim();
        if (connection == null) {
            toast(R.string.not_connected);
            return;
        }
        if (text.isEmpty()) return;

        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        // Socket writes can block, so keep them off the main thread.
        writeExecutor.execute(() -> connection.write(bytes));
        appendMessage(getString(R.string.message_me, text));
        writeMessage.setText("");
    }

    private void stopConnections() {
        if (serverThread != null) {
            serverThread.cancel();
            serverThread = null;
        }
        if (clientThread != null) {
            clientThread.cancel();
            clientThread = null;
        }
        if (sendReceive != null) {
            sendReceive.cancel();
            sendReceive = null;
        }
    }

    @SuppressLint("MissingPermission") // Only called after a successful connection.
    private void onConnected(BluetoothSocket socket) {
        BluetoothDevice remote = socket.getRemoteDevice();
        String name = hasConnectPermission() ? remote.getName() : null;
        remoteName = name != null ? name : remote.getAddress();

        SendReceive connection = new SendReceive(socket);
        sendReceive = connection;
        handler.obtainMessage(STATE_CONNECTED).sendToTarget();
        connection.start();
    }

    // endregion

    // region UI updates

    private boolean handleStateMessage(@NonNull Message msg) {
        switch (msg.what) {
            case STATE_LISTENING:
                status.setText(R.string.listening);
                break;
            case STATE_CONNECTING:
                status.setText(R.string.connecting);
                break;
            case STATE_CONNECTED:
                status.setText(R.string.connected);
                break;
            case STATE_CONNECTION_FAILED:
                status.setText(R.string.failed);
                break;
            case STATE_DISCONNECTED:
                // Ignore a late notice from a connection that has already been replaced.
                if (msg.obj == null || msg.obj == sendReceive) {
                    status.setText(R.string.disconnected);
                    sendReceive = null;
                }
                break;
            case STATE_MESSAGE_RECEIVED:
                String text = new String((byte[]) msg.obj, 0, msg.arg1, StandardCharsets.UTF_8);
                appendMessage(getString(R.string.message_them, remoteName, text));
                break;
            default:
                return false;
        }
        return true;
    }

    private void appendMessage(String line) {
        if (messageBox.length() > 0) messageBox.append("\n");
        messageBox.append(line);
    }

    private void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_LONG).show();
    }

    // endregion

    // region Threads

    /** Waits for one incoming connection, then hands the socket to {@link SendReceive}. */
    private class ServerThread extends Thread {
        private final BluetoothServerSocket serverSocket;

        @SuppressLint("MissingPermission") // Checked in runWhenBluetoothReady.
        ServerThread() {
            BluetoothServerSocket socket = null;
            try {
                socket = bluetoothAdapter.listenUsingRfcommWithServiceRecord(APP_NAME, MY_UUID);
            } catch (IOException | SecurityException e) {
                Log.e(TAG, "Could not open the server socket", e);
            }
            serverSocket = socket;
        }

        @Override
        public void run() {
            if (serverSocket == null) {
                handler.obtainMessage(STATE_CONNECTION_FAILED).sendToTarget();
                return;
            }
            handler.obtainMessage(STATE_LISTENING).sendToTarget();
            try {
                BluetoothSocket socket = serverSocket.accept();
                onConnected(socket);
            } catch (IOException e) {
                // accept() also throws when cancel() closes the socket.
                if (!isInterrupted()) {
                    Log.e(TAG, "Server accept failed", e);
                    handler.obtainMessage(STATE_CONNECTION_FAILED).sendToTarget();
                }
            } finally {
                closeQuietly();
            }
        }

        void cancel() {
            interrupt();
            closeQuietly();
        }

        private void closeQuietly() {
            try {
                if (serverSocket != null) serverSocket.close();
            } catch (IOException ignored) {
            }
        }
    }

    /** Connects to a paired device that is listening with the same UUID. */
    private class ClientThread extends Thread {
        private final BluetoothSocket socket;

        @SuppressLint("MissingPermission") // Checked in runWhenBluetoothReady.
        ClientThread(BluetoothDevice device) {
            BluetoothSocket created = null;
            try {
                created = device.createRfcommSocketToServiceRecord(MY_UUID);
            } catch (IOException | SecurityException e) {
                Log.e(TAG, "Could not create the client socket", e);
            }
            socket = created;
        }

        @SuppressLint("MissingPermission") // Checked in runWhenBluetoothReady.
        @Override
        public void run() {
            if (socket == null) {
                handler.obtainMessage(STATE_CONNECTION_FAILED).sendToTarget();
                return;
            }
            handler.obtainMessage(STATE_CONNECTING).sendToTarget();
            try {
                socket.connect();
                onConnected(socket);
            } catch (IOException | SecurityException e) {
                if (!isInterrupted()) {
                    Log.e(TAG, "Client connect failed", e);
                    handler.obtainMessage(STATE_CONNECTION_FAILED).sendToTarget();
                }
                cancel();
            }
        }

        void cancel() {
            interrupt();
            // Only close while still connecting; after a successful connect the socket
            // belongs to SendReceive.
            if (sendReceive == null || sendReceive.socket != socket) {
                try {
                    if (socket != null) socket.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    /** Reads and writes text over a connected socket. */
    private class SendReceive extends Thread {
        final BluetoothSocket socket;
        private final InputStream inputStream;
        private final OutputStream outputStream;
        private volatile boolean cancelled;

        SendReceive(BluetoothSocket socket) {
            this.socket = socket;
            InputStream in = null;
            OutputStream out = null;
            try {
                in = socket.getInputStream();
                out = socket.getOutputStream();
            } catch (IOException e) {
                Log.e(TAG, "Could not open socket streams", e);
            }
            inputStream = in;
            outputStream = out;
        }

        @Override
        public void run() {
            if (inputStream == null) {
                handler.obtainMessage(STATE_DISCONNECTED, this).sendToTarget();
                return;
            }
            byte[] buffer = new byte[1024];
            while (!cancelled) {
                try {
                    int count = inputStream.read(buffer);
                    if (count < 0) break;
                    // Copy the bytes: the buffer is reused by the next read before the
                    // main thread gets to show this message.
                    byte[] copy = new byte[count];
                    System.arraycopy(buffer, 0, copy, 0, count);
                    handler.obtainMessage(STATE_MESSAGE_RECEIVED, count, -1, copy).sendToTarget();
                } catch (IOException e) {
                    // The other phone went away. Stop instead of spinning on the error.
                    break;
                }
            }
            if (!cancelled) {
                handler.obtainMessage(STATE_DISCONNECTED, this).sendToTarget();
            }
            cancel();
        }

        void write(byte[] bytes) {
            if (outputStream == null) return;
            try {
                outputStream.write(bytes);
                outputStream.flush();
            } catch (IOException e) {
                Log.e(TAG, "Could not send the message", e);
                handler.obtainMessage(STATE_DISCONNECTED, this).sendToTarget();
            }
        }

        void cancel() {
            cancelled = true;
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    // endregion
}
