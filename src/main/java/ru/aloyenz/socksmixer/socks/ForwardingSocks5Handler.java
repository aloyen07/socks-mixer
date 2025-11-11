package ru.aloyenz.socksmixer.socks;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sockslib.client.CommandReplyMessage;
import sockslib.server.Session;
import sockslib.server.Socks5Handler;
import sockslib.server.msg.CommandMessage;
import sockslib.server.msg.CommandResponseMessage;
import sockslib.server.msg.ServerReply;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ForwardingSocks5Handler extends Socks5Handler {

    private static final Logger log = LoggerFactory.getLogger(ForwardingSocks5Handler.class);

    private final SocksClient proxy;

    public ForwardingSocks5Handler(SocksClient proxy) {
        this.proxy = proxy;
    }

    @Override
    public void handle(Session session) throws Exception {
        log.info("ForwardingSocks5Handler using proxy: {} and session: {}", proxy, session);
        super.handle(session);
    }

    private void doConnectInternal(Session session, CommandMessage commandMessage) throws IOException {
        // Some other host (for example, google). Requested by client
        SocketAddress addr = new InetSocketAddress(
                commandMessage.getHost() == null ?
                        commandMessage.getInetAddress().getHostAddress() : commandMessage.getHost(), commandMessage.getPort());
        log.info("[SOCKS5] CONNECT to {} via proxy {}:{}", addr, proxy.getProxy().getInetAddress(), proxy.getProxy().getPort());

        CommandReplyMessage msg = proxy.getProxy().requestConnect(addr);

        if (!msg.isSuccess()) {
            session.close();
            return;
        }

        // We need to build a pipe between client and target server via our proxy
        ServerReply reply;

        try {
            Socket upstreamSocket = proxy.createSocket(addr);
            if (!upstreamSocket.isConnected()) {

                reply = ServerReply.NETWORK_UNREACHABLE;
                reply(session, reply, upstreamSocket, true);

                log.warn("[SOCKS5] CONNECT failed: could not connect to upstream {}", addr);
                return;
            }

            Socket clientSocket = session.getSocket();

            // We need send success reply to client now
            reply = ServerReply.SUCCEEDED;
            reply(session, reply, upstreamSocket, false);

            clientSocket.setSoTimeout(0);
            upstreamSocket.setSoTimeout(0);
            clientSocket.setTcpNoDelay(true);
            upstreamSocket.setTcpNoDelay(true);

            // Redirecting data between client and upstream server
            try (ExecutorService exec = Executors.newFixedThreadPool(2)) {

                exec.submit(getCopyingThread(clientSocket, upstreamSocket, session));
                exec.submit(getCopyingThread(upstreamSocket, clientSocket, session));
            }

        } catch (IOException e) {
            reply = switch (e.getMessage()) {
                case "Connection refused" -> ServerReply.CONNECTION_REFUSED;
                case "Operation timed out", "Connection timed out" -> ServerReply.TTL_EXPIRED;
                case "Network is unreachable" -> ServerReply.NETWORK_UNREACHABLE;
                default -> ServerReply.GENERAL_SOCKS_SERVER_FAILURE;
            };

            logger.info("SESSION[{}] connect {} [{}] exception:{}", session.getId(),
                    session.getSocket().getInetAddress(), reply, e.getMessage());
            reply(session, reply, new Socket(), true);
        }

    }

    private Runnable getCopyingThread(Socket inputSocket, Socket outputSocket, Session session) {
        return () -> {
            try (InputStream in = inputSocket.getInputStream();
                 OutputStream out = outputSocket.getOutputStream()) {
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) != -1) {
                    out.write(buf, 0, r);
                    out.flush();
                }
            } catch (IOException e) {
                log.error("Error in data piping between {} and {}: {}", inputSocket.getRemoteSocketAddress(), outputSocket.getRemoteSocketAddress(), e.getMessage());
                session.close();
            } finally {
                closeQuietly(inputSocket);
                closeQuietly(outputSocket);
            }
        };
    }

    private void reply(Session session, ServerReply reply, Socket upstreamSocket, boolean close) throws IOException {

        CommandResponseMessage responseMessage =
                new CommandResponseMessage(5, reply, upstreamSocket.getInetAddress(), upstreamSocket.getPort());
        session.write(responseMessage);

        if (close) {
            session.close();
        }
    }

    private void closeQuietly(Socket s) {
        if (s == null) return;
        try { s.close(); } catch (IOException ignored) {}
    }

    @Override
    public void doConnect(Session session, CommandMessage commandMessage) throws IOException {
        try {
            doConnectInternal(session, commandMessage);
        } catch (Exception e) {
            log.error("[SOCKS5] Error in CONNECT request", e);
            throw e;
        }
    }

    private void doBindInternal(Session session, CommandMessage commandMessage) throws IOException {

    }

    @Override
    public void doBind(Session session, CommandMessage commandMessage) throws IOException {
        log.info("[SOCKS5] BIND request to {}:{} via proxy {}:{}", commandMessage.getHost(), commandMessage.getPort(), proxy.getProxy().getInetAddress(), proxy.getProxy().getPort());
        try {
            proxy.getProxy().requestBind(commandMessage.getInetAddress(), commandMessage.getPort());
        } catch (Exception e) {
            log.error("[SOCKS5] Error in BIND request", e);
            throw e;
        }
    }

    @Override
    public void doUDPAssociate(Session session, CommandMessage commandMessage) throws IOException {
        log.info("[SOCKS5] UDP ASSOCIATE request to {}:{} via proxy {}:{}", commandMessage.getHost(), commandMessage.getPort(), proxy.getProxy().getInetAddress(), proxy.getProxy().getPort());
        try {
            proxy.getProxy().requestUdpAssociate(commandMessage.getInetAddress(), commandMessage.getPort());
        } catch (Exception e) {
            log.error("[SOCKS5] Error in UDP ASSOCIATE request", e);
            throw e;
        }
    }

}
