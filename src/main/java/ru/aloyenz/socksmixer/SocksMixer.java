package ru.aloyenz.socksmixer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.aloyenz.socksmixer.config.MainConfig;
import ru.aloyenz.socksmixer.config.SocksConfig;
import ru.aloyenz.socksmixer.exception.ConfigurationException;
import ru.aloyenz.socksmixer.socks.ForwardingSocks5Handler;
import ru.aloyenz.socksmixer.socks.ForwardingSocksProxyServer;
import ru.aloyenz.socksmixer.socks.SocksClient;
import sockslib.common.SocksException;
import sockslib.common.methods.NoAuthenticationRequiredMethod;
import sockslib.common.methods.SocksMethodRegistry;
import sockslib.server.*;
import sockslib.server.manager.User;
import sockslib.server.msg.CommandMessage;

import java.io.File;
import java.io.IOException;
import java.net.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Made with love from freedom-lovers.
 */
public class SocksMixer {

    private static Logger log = LoggerFactory.getLogger(SocksMixer.class);
    private static MainConfig mainConfig;

    private static SocksProxyServer server;
    private static SocksClient proxy;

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
        if (mainConfig.user != null && mainConfig.password != null) {
            User user = new User(mainConfig.user, mainConfig.password);
            server = SocksProxyServerFactory.newUsernamePasswordAuthenticationServer(mainConfig.targetPort, user);
        } else {
            server = SocksProxyServerFactory.newNoAuthenticationServer();
            server.setSupportMethods(new NoAuthenticationRequiredMethod());
        }

        server.setBufferSize(1024 * 1024 * 5);
        server.setTimeout(100000);

        List<SocksConfig> configList = new ArrayList<>();
        configList.addAll(mainConfig.socksProxies);
        configList.sort((c1, c2) -> Integer.compare(c1.priority, c2.priority));

        try {
            proxy = new SocksClient(configList.getFirst());
            proxy.start();

            server.setBindAddr(InetAddress.getByName(mainConfig.targetHost));
            server.setProxy(proxy.getProxy());

            server.start();
        } catch (Exception e) {
            log.error("Failed to start SOCKS services.", e);
            return;
        }

    }
}
