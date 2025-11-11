# SocksMixer

This project is focused on managing SOCKS-5 proxies within a system. It allows you to combine multiple proxies into one, 
set traffic routing rules (Split Tunneling), and create Fallback servers.

The program runs its own SOCKS-5 server, through which traffic is proxied to the desired proxies.

**Please do not use this software for illegal activities or to circumvent any restrictions. Use it only for legitimate 
and safe purposes. The author is NOT liable for any consequences you may face or for any legal issues arising from your use.**

## Configure

Simple JSON configuration file (place it into `config.json` at the same directory as the executable) without comments:

```json
{
  "target_host": "127.0.0.1", // Host where the SocksMixer server will run
  "target_port": 10818, // Port where the SocksMixer server will run
  "socks_proxies": [
    {
      "id": 0, // ID of server
      "type": "REMOTE", // Type. Program will be connects to remote proxy
      "name": "Some proxy",
      "host": "127.0.0.1", // Host of remote proxy (for example, your running XRay instance)
      "port": 10808, // Port of remote proxy
      "priority": 10 // Priority of this proxy. It's defines the order of usage in Fallback mode
    },
    {
      "id": 1,
      "type": "LOOPBACK", // If LOOPBACK, server will be start new SOCKS-5 instance on your machine
      "name": "Loopback proxy",
      "host": "127.0.0.1",
      "port": 10809,
      "priority": 20
    }
  ],
  "split_tunneling_rules": {
    "strategy": "ENABLED", // Or NONE
    "default_proxy_id": 1, // Default proxy ID for traffic that doesn't match any rule
    "rules": [
      {
        "sites": [
          {
            "host": "145.111.160.34.bc.googleusercontent.com" // Host or IP address
          }
        ],
        "proxy_id": 0 // Proxy ID for this rule
      }
    ]
  }
}
```

## Starting

Program can start with just one command:
```shell
java -jar SocksMixer.jar
```

Arguments:
- `--config <path>` (or `-c`) - Path to configuration file. Default is `config.json` in the same directory as executable.
- `--force-create-config` (or `-f`) - If true, config will be created even if config file is not exists.
- `--version` (or `-v`) - Show version information and exit.
