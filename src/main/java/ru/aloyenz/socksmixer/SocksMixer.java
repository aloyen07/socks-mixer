package ru.aloyenz.socksmixer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.aloyenz.socksmixer.config.MainConfig;
import ru.aloyenz.socksmixer.config.SocksConfig;
import ru.aloyenz.socksmixer.exception.ConfigurationException;
import ru.aloyenz.socksmixer.socks.*;
import sockslib.common.methods.NoAuthenticationRequiredMethod;
import sockslib.common.methods.SocksMethodRegistry;
import sockslib.common.methods.UsernamePasswordMethod;
import sockslib.server.*;
import sockslib.server.manager.User;

import java.io.File;
import java.net.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Made with love from freedom-lovers.
 */
public class SocksMixer {

    private static Logger log = LoggerFactory.getLogger(SocksMixer.class);
    private static MainConfig mainConfig;

    private static SplittableSocksProxyServer server;

    @SuppressWarnings("all") // Path traversal in args. Suppressing it as this is a CLI application.
    public static void main(String[] args) {

        String configFilePath = "config.json";
        boolean forceCreateConfig = false;

        int id = 0;
        for (String arg : args) {
            switch (arg) {
                case "--version", "-v" -> {
                    System.out.println("SocksMixer v1.0 by Aloyenz");
                    return;
                }
                case "--help", "-h" -> {
                    // TODO: Add help message
                    System.out.println("Help message is not implemented yet.");
                    return;
                }
                case "--config", "-c" -> {
                    if (args.length >= id + 2) {
                        configFilePath = args[id + 1];
                    } else {
                        log.error("No config file path specified after {}. Cannot proceed.", arg);
                        return;
                    }
                }
                case "--force-create-config", "-f" -> forceCreateConfig = true;
            }

            id++;
        }

        log.info("Starting SocksMixer v1.0 by Aloyenz...");
        log.info("Loading config...");

        File configFile = new File(configFilePath);
        if (!configFile.exists()) {
            if (!forceCreateConfig) {
                log.error("SocksMixer config file does not exist at path {}. Cannot proceed.", configFile.getAbsolutePath());
                return;
            }
        }

        try {
            mainConfig = MainConfig.loadAndSave(configFile);
            try {
                mainConfig.checkAll();
            } catch (ConfigurationException e) {
                log.error("SocksMixer config check failed: {}", e.getMessage());
                log.debug("Exception...", e);
                return;
            }
            log.info("Config loaded successfully.");
        } catch (Exception e) {
            log.error("Failed to load or save config file at path {}. Cannot proceed.", configFile.getAbsolutePath(), e);
            return;
        }

        log.info("Adding registries...");
        SocksMethodRegistry.putMethod(new NoAuthenticationRequiredMethod());

        log.info("Starting SOCKS services...");
        server = new SplittableSocksProxyServer(SplittableSocks5Handler.class, mainConfig.targetPort);

        if (mainConfig.user != null && mainConfig.password != null) {
            User user = new User(mainConfig.user, mainConfig.password);
            UsernamePasswordAuthenticator authenticator = new UsernamePasswordAuthenticator();
            authenticator.addUser(user.getUsername(), user.getPassword());
            server.setSupportMethods(new UsernamePasswordMethod(authenticator));
        } else {
            server.setSupportMethods(new NoAuthenticationRequiredMethod());
        }

        server.setBufferSize(1024 * 1024 * 5);
        server.setTimeout(100000);

        List<SocksConfig> configList = new ArrayList<>();
        configList.addAll(mainConfig.socksProxies);
        configList.sort((c1, c2) -> Integer.compare(c1.priority, c2.priority));

        try {

            ConnectionStore store = new ConnectionStore(mainConfig.socksProxies);
            store.buildConnections();
            store.startAll();

            SplitTunnelingManager splitTunnelingManager = new SplitTunnelingManager(store, mainConfig.splitTunnelingRules);

            server.setBindAddr(InetAddress.getByName(mainConfig.targetHost));
            server.setSplitTunneling(splitTunnelingManager);

            server.start();
        } catch (Exception e) {
            log.error("Failed to start SOCKS services.", e);
            return;
        }

    }
}
