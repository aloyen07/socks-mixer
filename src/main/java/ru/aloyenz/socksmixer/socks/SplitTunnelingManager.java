package ru.aloyenz.socksmixer.socks;

import ru.aloyenz.socksmixer.config.SplitTunnelingRulesConfig;

public class SplitTunnelingManager {

    private final ConnectionStore store;
    private final SplitTunnelingRulesConfig config;

    public SplitTunnelingManager(ConnectionStore connectionStore, SplitTunnelingRulesConfig config) {
        this.store = connectionStore;
        this.config = config;
    }

    public SocksClient getClientByRule(String host, String ip, int port) {
        // Filtering...
        if (config.strategy == SplitTunnelingRulesConfig.Strategy.NONE) {
            return store.getNextActiveClient();
        }

        for (SplitTunnelingRulesConfig.SplitTunnelingRule rule : config.rules) {
            if (rule.matches(host, ip, port)) {
                return store.getClient(rule.proxyId);
            }
        }

        return store.getClient(config.defaultProxyId);
    }

    public ConnectionStore getConnectionStore() {
        return store;
    }
}
