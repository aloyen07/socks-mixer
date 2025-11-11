package ru.aloyenz.socksmixer.socks;

import sockslib.server.BasicSocksProxyServer;
import sockslib.server.SocksHandler;

import java.util.concurrent.ExecutorService;

public class ForwardingSocksProxyServer extends BasicSocksProxyServer {
    public ForwardingSocksProxyServer(Class<? extends SocksHandler> socketHandlerClass) {
        super(socketHandlerClass);
    }

    public ForwardingSocksProxyServer(Class<? extends SocksHandler> socketHandlerClass, int port) {
        super(socketHandlerClass, port);
    }

    public ForwardingSocksProxyServer(Class<? extends SocksHandler> socketHandlerClass, ExecutorService executorService) {
        super(socketHandlerClass, executorService);
    }

    public ForwardingSocksProxyServer(Class<? extends SocksHandler> socketHandlerClass, int port, ExecutorService executorService) {
        super(socketHandlerClass, port, executorService);
    }

    private SocksClient client;

    public void initClient(SocksClient client) {
        this.client = client;
    }

    @Override
    public SocksHandler createSocksHandler() {
        return new ForwardingSocks5Handler(client);
    }

    @Override
    public void initializeSocksHandler(SocksHandler socksHandler) {
        super.initializeSocksHandler(socksHandler);
    }
}
