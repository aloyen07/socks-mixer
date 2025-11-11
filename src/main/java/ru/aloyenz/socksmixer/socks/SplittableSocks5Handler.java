package ru.aloyenz.socksmixer.socks;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sockslib.client.SocksProxy;
import sockslib.client.SocksSocket;
import sockslib.common.ProtocolErrorException;
import sockslib.common.methods.SocksMethod;
import sockslib.server.*;
import sockslib.server.io.Pipe;
import sockslib.server.io.SocketPipe;
import sockslib.server.msg.*;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

public class SplittableSocks5Handler implements SocksHandler {

    private static final Logger log = LoggerFactory.getLogger(SplittableSocks5Handler.class);

    /**
     * Protocol version.
     */
    private static final int VERSION = 0x5;

    /**
     * Session.
     */
    private Session session;

    /**
     * Method selector.
     */
    private MethodSelector methodSelector;

    private int bufferSize;

    private int idleTime = 2000;

    private SocksProxyServer socksProxyServer;

    private SessionManager sessionManager;

    private SplitTunnelingManager splitTunnelingManager;

    @Override
    public void handle(Session session) throws Exception {
        sessionManager = getSocksProxyServer().getSessionManager();
        sessionManager.sessionOnCreate(session);

        MethodSelectionMessage msg = new MethodSelectionMessage();
        session.read(msg);

        if (msg.getVersion() != VERSION) {
            throw new ProtocolErrorException();
        }
        SocksMethod selectedMethod = methodSelector.select(msg);

        log.debug("SESSION[{}] Response client:{}", session.getId(), selectedMethod.getMethodName());
        // send select method.
        session.write(new MethodSelectionResponseMessage(VERSION, selectedMethod));

        // do method.
        selectedMethod.doMethod(session);

        CommandMessage commandMessage = new CommandMessage();
        session.read(commandMessage); // Read command request.


        // If there is a SOCKS exception in command message, It will send a right response to client.
        if (commandMessage.hasSocksException()) {
            ServerReply serverReply = commandMessage.getSocksException().getServerReply();
            session.write(new CommandResponseMessage(serverReply));
            log.info("SESSION[{}] will close, because {}", session.getId(), serverReply);
            return;
        }

        // **************************** DO COMMAND ****************************************** //
        sessionManager.sessionOnCommand(session, commandMessage);
        switch (commandMessage.getCommand()) {
            case BIND:
                doBind(session, commandMessage);
                break;
            case CONNECT:
                doConnect(session, commandMessage);
                break;
            case UDP_ASSOCIATE:
                doUDPAssociate(session, commandMessage);
                break;
        }
    }

    @Override
    public void doConnect(Session session, CommandMessage commandMessage) throws IOException {

        ServerReply reply;
        Socket socket = null;
        InetAddress bindAddress;
        int bindPort = 0;
        InetAddress remoteServerAddress = commandMessage.getInetAddress();
        int remoteServerPort = commandMessage.getPort();

        // set default bind address.
        byte[] defaultAddress = {0, 0, 0, 0};
        bindAddress = InetAddress.getByAddress(defaultAddress);
        // DO connect
        try {
            // Connect directly.
            SocksProxy proxy = getProxy(remoteServerAddress, remoteServerPort);
            if (proxy == null) {
                socket = new Socket(remoteServerAddress, remoteServerPort);
            } else {
                socket = new SocksSocket(proxy, remoteServerAddress, remoteServerPort);
            }
            bindAddress = socket.getLocalAddress();
            bindPort = socket.getLocalPort();
            reply = ServerReply.SUCCEEDED;

        } catch (IOException e) {
            reply = switch (e.getMessage()) {
                case "Connection refused" -> ServerReply.CONNECTION_REFUSED;
                case "Operation timed out", "Connection timed out" -> ServerReply.TTL_EXPIRED;
                case "Network is unreachable" -> ServerReply.NETWORK_UNREACHABLE;
                default -> ServerReply.GENERAL_SOCKS_SERVER_FAILURE;
            };
            log.info("SESSION[{}] connect {} [{}] exception:{}", session.getId(), new
                    InetSocketAddress(remoteServerAddress, remoteServerPort), reply, e.getMessage());
        }

        CommandResponseMessage responseMessage =
                new CommandResponseMessage(VERSION, reply, bindAddress, bindPort);
        session.write(responseMessage);
        if (reply != ServerReply.SUCCEEDED) {
            session.close();
            return;
        }

        Pipe pipe = new SocketPipe(session.getSocket(), socket);
        pipe.setName("SESSION[" + session.getId() + "]");
        pipe.setBufferSize(bufferSize);
        if(getSocksProxyServer().getPipeInitializer() != null){
            pipe = getSocksProxyServer().getPipeInitializer().initialize(pipe);
        }
        pipe.start(); // This method will build tow thread to run tow internal pipes.

        // wait for pipe exit.
        while (pipe.isRunning()) {
            try {
                Thread.sleep(idleTime);
            } catch (InterruptedException e) {
                pipe.stop();
                session.close();
                log.info("SESSION[{}] closed", session.getId());
            }
        }

    }

    @Override
    public void doBind(Session session, CommandMessage commandMessage) throws IOException {

        // TODO: Proxy via outer server logic for BIND
        ServerSocket serverSocket = new ServerSocket(commandMessage.getPort());
        int bindPort = serverSocket.getLocalPort();
        Socket socket;
        log.info("Create TCP server bind at {} for session[{}]", serverSocket
                .getLocalSocketAddress(), session.getId());
        session.write(new CommandResponseMessage(VERSION, ServerReply.SUCCEEDED, serverSocket
                .getInetAddress(), bindPort));

        socket = serverSocket.accept();
        session.write(new CommandResponseMessage(VERSION, ServerReply.SUCCEEDED, socket
                .getLocalAddress(), socket.getLocalPort()));

        Pipe pipe = new SocketPipe(session.getSocket(), socket);
        pipe.setBufferSize(bufferSize);
        pipe.start();

        // wait for pipe exit.
        while (pipe.isRunning()) {
            try {
                Thread.sleep(idleTime);
            } catch (InterruptedException e) {
                pipe.stop();
                session.close();
                log.info("Session[{}] in BIND closed", session.getId());
            }
        }
        serverSocket.close();
        // throw new NotImplementException("Not implement BIND command");
    }

    @Override
    public void doUDPAssociate(Session session, CommandMessage commandMessage) throws IOException {

        // TODO: Proxy via outer server logic for UDP associate
        UDPRelayServer udpRelayServer =
                new UDPRelayServer(((InetSocketAddress) session.getClientAddress()).getAddress(),
                        commandMessage.getPort());
        InetSocketAddress socketAddress = (InetSocketAddress) udpRelayServer.start();
        log.info("Create UDP relay server at[{}] for {}", socketAddress, commandMessage
                .getSocketAddress());
        session.write(new CommandResponseMessage(VERSION, ServerReply.SUCCEEDED, InetAddress
                .getLocalHost(), socketAddress.getPort()));
        while (udpRelayServer.isRunning()) {
            try {
                Thread.sleep(idleTime);
            } catch (InterruptedException e) {
                session.close();
                log.info("Session[{}] in UDP_ASSOC closed", session.getId());
            }
            if (session.isClose()) {
                udpRelayServer.stop();
                log.debug("UDP relay server for session[{}] is closed", session.getId());
            }

        }

    }

    @Override
    public void setSession(Session session) {
        this.session = session;
    }


    @Override
    public void run() {
        try {
            handle(session);
        } catch (Exception e) {
            sessionManager.sessionOnException(session, e);
        } finally {
            session.close();
            sessionManager.sessionOnClose(session);
        }
    }

    @Override
    public MethodSelector getMethodSelector() {
        return methodSelector;
    }

    @Override
    public void setMethodSelector(MethodSelector methodSelector) {
        this.methodSelector = methodSelector;
    }

    @Override
    public int getBufferSize() {
        return bufferSize;
    }

    @Override
    public void setBufferSize(int bufferSize) {
        this.bufferSize = bufferSize;
    }


    @Override
    public int getIdleTime() {
        return idleTime;
    }

    @Override
    public void setIdleTime(int idleTime) {
        this.idleTime = idleTime;
    }

    public void setSplitTunneling(SplitTunnelingManager manager) {
        this.splitTunnelingManager = manager;
    }

    public SocksProxy getProxy(InetAddress address, int port) {
        SocksProxy proxy = splitTunnelingManager.getClientByRule(
                address.getHostName(), address.getHostAddress(), port
        ).getProxy();

        if (proxy != null) {
            log.debug("Using proxy for session[{}] with address {}", session.getId(), proxy.getInetAddress());
            if (proxy.getProxySocket().isClosed()) {
                log.warn("Session[{}] is closed", session.getId());
            }
        } else {
            log.warn("Proxy is null for session[{}]", session.getId());
        }

        return proxy;
    }

    @Override
    public void setProxy(SocksProxy proxy) {
        // NOP
    }

    @Override
    public SocksProxyServer getSocksProxyServer() {
        return socksProxyServer;
    }

    @Override
    public void setSocksProxyServer(SocksProxyServer socksProxyServer) {
        this.socksProxyServer = socksProxyServer;
    }

}
