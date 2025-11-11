package ru.aloyenz.socksmixer.socks;

import ru.aloyenz.socksmixer.config.SocksConfig;
import sockslib.client.Socks5;
import sockslib.client.SocksProxy;

import java.io.IOException;
import java.net.InetSocketAddress;

public class SocksClient {

    private final SocksConfig config;
    private final int priority;
    private final InetSocketAddress proxyAddress;
    private SocksProxy proxy;

    public SocksClient(SocksConfig config) {
        this.config = config;
        this.priority = config.priority;
        this.proxyAddress = new InetSocketAddress(config.host, config.port);
    }

    public int getPriority() {
        return priority;
    }

    public SocksProxy getProxy() {
        return proxy;
    }

    public InetSocketAddress getProxyAddress() {
        return proxyAddress;
    }

    public void start() throws IOException {
        if (config.password != null && config.username != null) {
            proxy = new Socks5(proxyAddress, config.username, config.password);
        } else {
            proxy = new Socks5(proxyAddress);
        }

        proxy.buildConnection();
    }
}
