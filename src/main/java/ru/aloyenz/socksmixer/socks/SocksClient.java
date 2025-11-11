package ru.aloyenz.socksmixer.socks;

import ru.aloyenz.socksmixer.config.SocksConfig;
import sockslib.client.Socks5;
import sockslib.client.Socks5DatagramSocket;
import sockslib.client.SocksProxy;
import sockslib.client.SocksSocket;
import sockslib.server.Socks5Handler;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;

public class SocksClient {

    private final SocksConfig config;
    private SocksProxy proxy;
    private DatagramSocket udp;

    public SocksClient(SocksConfig config) {
        this.config = config;
    }

    public SocksProxy getProxy() {
        return proxy;
    }

    public void start() throws IOException {
        proxy = new Socks5(new InetSocketAddress(config.host, config.port));
        proxy.buildConnection();
        //udp = new Socks5DatagramSocket(proxy);
    }

    public Socket createSocket(SocketAddress addr) throws IOException {
        if (proxy == null) {
            throw new IOException("Proxy is not initialized. Call start() first.");
        }
        return new SocksSocket(proxy, addr);
    }
}
