package com.example.data

object EngineBlueprints {

    fun generateDockerCompose(
        servers: List<HostingServer>,
        nodes: List<HostingNode>,
        bots: List<BotConfig>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# RMA Engine v1.0 - Custom Orchestration (No Pterodactyl)")
        sb.appendLine("# Deploy on Ubuntu VPS with Docker Compose v2+")
        sb.appendLine("services:")
        sb.appendLine("  rma-postgres:")
        sb.appendLine("    image: postgres:16-alpine")
        sb.appendLine("    restart: unless-stopped")
        sb.appendLine("    environment:")
        sb.appendLine("      POSTGRES_DB: rma_network")
        sb.appendLine("      POSTGRES_USER: rma_engine")
        sb.appendLine("      POSTGRES_PASSWORD: \${RMA_DB_PASSWORD:?Set RMA_DB_PASSWORD in .env}")
        sb.appendLine("    volumes:")
        sb.appendLine("      - rma_pgdata:/var/lib/postgresql/data")
        sb.appendLine()
        sb.appendLine("  rma-redis:")
        sb.appendLine("    image: redis:7-alpine")
        sb.appendLine("    restart: unless-stopped")
        sb.appendLine("    command: redis-server --requirepass \${RMA_REDIS_PASSWORD:?Set in .env}")
        sb.appendLine()
        sb.appendLine("  rma-velocity-proxy:")
        sb.appendLine("    image: itzg/mc-proxy:latest")
        sb.appendLine("    restart: unless-stopped")
        sb.appendLine("    environment:")
        sb.appendLine("      TYPE: VELOCITY")
        sb.appendLine("      ENABLE_GEYSER: \"true\"")
        sb.appendLine("      ENABLE_FLOODGATE: \"true\"")
        sb.appendLine("      MEMORY: \"4G\"")
        sb.appendLine("      # 1,000-Player Cluster Entrypoint (Requires dedicated multi-core VPS/node pool, not phone hardware alone)")
        sb.appendLine("      # All-Versions Support: ViaVersion + ViaBackwards + ViaRewind (Java 1.8 - 26.4.1 + Bedrock Latest)")
        sb.appendLine("    ports:")
        sb.appendLine("      - \"25565:25565\"")
        sb.appendLine("      - \"19132:19132/udp\"")
        sb.appendLine("    user: \"1000:1000\"")
        sb.appendLine("    security_opt: [no-new-privileges:true]")
        sb.appendLine()

        servers.forEach { srv ->
            val slug = srv.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "srv" }
            val img = if (srv.edition == "BEDROCK") "itzg/minecraft-bedrock-server:latest" else "itzg/minecraft-server:latest"
            val effectivePlugins = if (srv.supportAllVersions) {
                (srv.plugins + RMA_OPTIMIZATION_PLUGINS).distinct()
            } else {
                srv.plugins
            }
            sb.appendLine("  rma-$slug:")
            sb.appendLine("    image: $img")
            sb.appendLine("    restart: on-failure:3")
            sb.appendLine("    user: \"1000:1000\"")
            sb.appendLine("    security_opt: [no-new-privileges:true]")
            sb.appendLine("    environment:")
            sb.appendLine("      EULA: \"TRUE\"")
            sb.appendLine("      ONLINE_MODE: \"TRUE\"")
            sb.appendLine("      TYPE: \"${srv.software}\"")
            sb.appendLine("      VERSION: \"${srv.mcVersion}\"")
            sb.appendLine("      MEMORY: \"${srv.ramMb}M\"")
            sb.appendLine("      MAX_PLAYERS: \"${srv.maxPlayers}\"")
            sb.appendLine("      USE_AIKAR_FLAGS: \"true\"")
            sb.appendLine("      VIEW_DISTANCE: \"6\"")
            sb.appendLine("      SIMULATION_DISTANCE: \"4\"")
            sb.appendLine("      NETWORK_COMPRESSION_THRESHOLD: \"256\"")
            sb.appendLine("      # Java IP: ${srv.hostAddress}:${srv.port} | Bedrock IP: ${srv.bedrockAddress}:${srv.bedrockPort}")
            if (srv.supportAllVersions) {
                sb.appendLine("      # All-Versions Enabled: Java 1.8-26.4.1 + Bedrock Latest (ViaVersion/Backwards/Rewind + Geyser/Floodgate)")
            }
            if (effectivePlugins.isNotEmpty()) {
                sb.appendLine("      # Recommended plugins: ${effectivePlugins.joinToString(", ")}")
            }
            sb.appendLine("    ports:")
            if (srv.edition == "CROSSPLAY") {
                sb.appendLine("      - \"${srv.port}:25565\"")
                sb.appendLine("      - \"${srv.bedrockPort}:19132/udp\"")
            } else {
                val hostPort = if (srv.edition == "BEDROCK") srv.bedrockPort else srv.port
                val containerPort = if (srv.edition == "BEDROCK") "19132/udp" else "25565"
                sb.appendLine("      - \"$hostPort:$containerPort\"")
            }
            sb.appendLine("    deploy:")
            sb.appendLine("      resources:")
            sb.appendLine("        limits:")
            sb.appendLine("          cpus: \"${srv.cpuCores}.0\"")
            sb.appendLine("          memory: \"${srv.ramMb}M\"")
            sb.appendLine("    volumes:")
            sb.appendLine("      - ./data/$slug:/data")
            sb.appendLine()
        }

        if (bots.isNotEmpty()) {
            sb.appendLine("  rma-discord-bots:")
            sb.appendLine("    image: node:20-alpine")
            sb.appendLine("    restart: unless-stopped")
            sb.appendLine("    user: \"1000:1000\"")
            sb.appendLine("    environment:")
            sb.appendLine("      DISCORD_INVITE: \"$RMA_DISCORD_INVITE_URL\"")
            sb.appendLine("      DISCORD_BOT_TOKEN: \${DISCORD_BOT_TOKEN:?Set in .env}")
            sb.appendLine("      RMA_ENGINE_API: http://rma-engine-api:4000")
            sb.appendLine("    command: sh -c \"node /app/bots/index.js\"")
            sb.appendLine()
        }

        sb.appendLine("  # Registered distributed nodes count: ${nodes.size}")
        sb.appendLine("volumes:")
        sb.appendLine("  rma_pgdata:")
        return sb.toString()
    }

    fun generateScheduleAndFailoverPolicy(
        servers: List<HostingServer>,
        nodes: List<HostingNode>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("{")
        sb.appendLine("  \"engine\": \"RMA Engine v1.0\",")
        sb.appendLine("  \"rootAccessForUsersOrAi\": false,")
        sb.appendLine("  \"failover\": {")
        sb.appendLine("    \"heartbeatTimeoutSeconds\": 45,")
        sb.appendLine("    \"verifyRetries\": 3,")
        sb.appendLine("    \"backupSyncMode\": \"incremental_snapshot\",")
        sb.appendLine("    \"registeredNodes\": [")
        nodes.forEachIndexed { idx, n ->
            val comma = if (idx < nodes.lastIndex) "," else ""
            sb.appendLine("      {\"name\": \"${n.nodeName}\", \"platform\": \"${n.platform}\", \"priority\": ${n.failoverPriority}, \"consent\": ${n.consentAccepted}, \"sharing\": ${n.sharingEnabled}, \"ramSharedGb\": ${n.ramSharedGb}}$comma")
        }
        sb.appendLine("    ]")
        sb.appendLine("  },")
        sb.appendLine("  \"autoSchedules\": [")
        servers.forEachIndexed { idx, s ->
            val comma = if (idx < servers.lastIndex) "," else ""
            sb.appendLine("    {\"server\": \"${s.name}\", \"autoStart\": ${s.autoStartEnabled}, \"startAt\": \"${s.autoStartTime}\", \"autoStop\": ${s.autoStopEnabled}, \"stopAt\": \"${s.autoStopTime}\"}$comma")
        }
        sb.appendLine("  ]")
        sb.appendLine("}")
        return sb.toString()
    }

    fun generateUbuntuSetupScript(): String = """
        #!/usr/bin/env bash
        # RMA Hosting + RMA Engine VPS Bootstrap (Ubuntu 22.04/24.04)
        set -euo pipefail
        echo "[1/4] Updating system packages..."
        sudo apt-get update && sudo apt-get install -y ca-certificates curl jq ufw
        echo "[2/4] Installing Docker Engine (No Pterodactyl)..."
        curl -fsSL https://get.docker.com | sh
        echo "[3/4] Configuring Firewall (Java 25565, Bedrock 19132/udp, HTTPS 443)..."
        sudo ufw allow 22/tcp && sudo ufw allow 443/tcp
        sudo ufw allow 25565/tcp && sudo ufw allow 19132/udp
        echo "[4/4] Ready! Place docker-compose.yml and .env secrets, then run:"
        echo "docker compose up -d"
    """.trimIndent()

    fun generateHighCapacityConfig(maxPlayers: Int = RMA_HIGH_CAPACITY_PLAYERS.toInt()): String {
        val proxyCount = (maxPlayers / 2500).coerceIn(1, 40)
        val shardCount = (maxPlayers / 250).coerceIn(1, 400)
        return """
        # ===== RMA Hyper-Scale Multi-Proxy Cluster ($maxPlayers Players Target) =====
        # Global Entry: GeoDNS / Anycast Load Balancer (DDoS Protected TCP 25565 / UDP 19132)
        # Proxy Fleet: ~$proxyCount x Velocity / Gate Proxies (each handling ~2,500 players)
        # Backend Fleet: ~$shardCount x Paper/Purpur/Folia Shards (each 200-250 players)
        # Sync Layer: Redis Cluster (cross-proxy player/chat/queue) + PostgreSQL HA

        # ===== velocity.toml (Per Proxy Instance) =====
        bind = "0.0.0.0:25565"
        online-mode = true
        show-max-players = $maxPlayers
        compression-threshold = 256
        login-ratelimit = 2500
        player-info-forwarding-mode = "modern"

        # ===== server.properties (Per Backend Shard) =====
        online-mode=true
        max-players=250
        view-distance=6
        simulation-distance=4
        network-compression-threshold=256
        max-tick-time=60000
        entity-broadcast-range-percentage=75
        sync-chunk-writes=false

        # ===== Honest Engineering Note =====
        # Neither a phone nor a single VPS can physically run 100,000 concurrent players.
        # Real 100K-player networks split traffic across dozens of proxies + hundreds of
        # dedicated bare-metal shards with RedisBungee/Velocity-Redis + spark + Chunky.
        """.trimIndent()
    }
}
