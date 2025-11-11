package ru.aloyenz.socksmixer.socks;

import sockslib.server.BasicSocksProxyServer;
import sockslib.server.SocksHandler;

public class SplittableSocksProxyServer extends BasicSocksProxyServer {

    private SplitTunnelingManager splitTunnelingManager;

    public SplittableSocksProxyServer(Class<? extends SocksHandler> socketHandlerClass, int port) {
        super(socketHandlerClass, port);
    }

    public void setSplitTunneling(SplitTunnelingManager manager) {
        this.splitTunnelingManager = manager;
    }

    @Override
    public SocksHandler createSocksHandler() {
        SplittableSocks5Handler handler = new SplittableSocks5Handler();
        handler.setSplitTunneling(splitTunnelingManager);
        return handler;
    }

    @Override
    public void initializeSocksHandler(SocksHandler socksHandler) {
        super.initializeSocksHandler(socksHandler);
    }
}
