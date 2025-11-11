package ru.aloyenz.socksmixer.socks;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.aloyenz.socksmixer.config.SocksConfig;
import sockslib.server.SocksProxyServer;
import sockslib.server.SocksProxyServerFactory;
import sockslib.server.manager.User;

import java.util.*;
import java.util.stream.Collectors;

public class ConnectionStore {

    private static Logger logger = LoggerFactory.getLogger(ConnectionStore.class);

    private final List<SocksConfig> configs;

    private final LinkedHashMap<Integer, SocksClient> connections = new LinkedHashMap<>();
    private final List<SocksProxyServer> proxyServers = new ArrayList<>();

    public ConnectionStore(List<SocksConfig> config) {
        this.configs = config;
    }

    public void buildConnections() {
        for (SocksConfig config : configs) {

            if (config.type == SocksConfig.Type.LOOPBACK) {
                // We need to start a new server
                SocksProxyServer server;
                if (config.password != null && config.name != null) {
                    server = SocksProxyServerFactory.newUsernamePasswordAuthenticationServer(
                            config.port, new User(config.name, config.password)
                    );
                } else {
                    server = SocksProxyServerFactory.newNoAuthenticationServer(config.port);
                }

                proxyServers.add(server);
            }

            SocksClient socksClient = new SocksClient(config);
            connections.put(config.id, socksClient);
        }

        // Sort by priority
        Map<Integer, SocksClient> sorted = connections.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByValue(
                        (c1, c2) -> Integer.compare(c2.getPriority(), c1.getPriority())
                ))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        connections.clear();
        connections.putAll(sorted);
    }

    public void startAll() {
        for (SocksProxyServer server : proxyServers) {
            try {
                server.start();
            } catch (Exception e) {
                logger.error("Failed to start loopback SOCKS proxy server on port {}", server.getProxy().getInetAddress(), e);
            }
        }

        for (SocksClient client : connections.values()) {
            try {
                client.start();
                logger.info("Started connection to SOCKS proxy {}:{}",
                        client.getProxyAddress().getHostString(), client.getProxyAddress().getPort());
            } catch (Exception e) {
                logger.error("Failed to start connection to SOCKS proxy {}:{}",
                        client.getProxyAddress().getHostString(), client.getProxyAddress().getPort(), e);
            }
        }

        logger.info("All connections started");
    }

    @Nullable
    public SocksClient getClient(int id) {
        return connections.get(id);
    }

    @Nullable
    public SocksClient getNextActiveClient() {
        for (SocksClient client : connections.values()) {
            if (client.getProxy() != null && client.getProxy().getProxySocket().isConnected()) {
                return client;
            }
        }

        return null;
    }
}
