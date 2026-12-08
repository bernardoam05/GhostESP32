package com.ghostesp.painel

/**
 * Um comando do Ghost ESP apresentado na lista.
 *
 * @param label     Nome/rótulo mostrado ao utilizador.
 * @param command   O comando-base enviado à placa.
 * @param help      Explicação curta (uma linha).
 * @param details   Explicação longa opcional (como funciona + exemplo), mostrada
 *                  ao tocar no "?" da linha.
 * @param argHint   Se não for nulo, mostra um campo de input com esta dica;
 *                  o valor escrito é acrescentado ao comando (base + " " + arg).
 */
data class CommandSpec(
    val label: String,
    val command: String,
    val help: String,
    val details: String? = null,
    val argHint: String? = null,
) {
    val needsArg: Boolean get() = argHint != null

    /** Comando final a enviar, juntando o argumento quando existe. */
    fun build(arg: String): String {
        val a = arg.trim()
        return if (needsArg && a.isNotEmpty()) "$command $a" else command
    }
}

/**
 * Categoria de comandos.
 *
 * @param note     Aviso curto (ex.: "só autorizados").
 * @param danger   Se verdadeiro, desenha-se em cor de aviso.
 * @param requires Se não for nulo, a categoria está indisponível neste hardware
 *                 (texto explicativo) e os botões ficam desativados.
 */
data class CommandCategory(
    val title: String,
    val commands: List<CommandSpec>,
    val note: String? = null,
    val danger: Boolean = false,
    val requires: String? = null,
)

/** Um passo de uma macro: comando + espera (ms) antes do passo seguinte. */
data class MacroStep(val command: String, val delayMsAfter: Long = 500)

/** Uma sequência de comandos de 1 toque. */
data class MacroSpec(
    val label: String,
    val help: String,
    val steps: List<MacroStep>,
    val danger: Boolean = false,
    val needsSelection: Boolean = false,
)

object GhostEspCommands {

    val bauds: List<Int> = listOf(115200, 921600, 460800, 230400)

    /**
     * Sequência de scan que alimenta a lista de redes tocável.
     * O próprio `scanap` imprime a lista ao fim de ~5s; NÃO se usa `stopscan`
     * nem `list -a` depois, porque `stopscan` apaga os resultados do scan.
     */
    val scanSteps: List<MacroStep> = listOf(
        MacroStep("scanap", 0),
    )

    val categories: List<CommandCategory> = listOf(
        CommandCategory(
            title = "Básicos",
            commands = listOf(
                CommandSpec(
                    "help", "help", "Lista todos os comandos da tua versão. Começa por aqui.",
                    details = "Mostra os comandos suportados pela tua versão do firmware, agrupados por categoria. O output pode ser longo.\n\nExemplo: 'help' lista tudo; 'help wifi' mostra só os de WiFi.",
                ),
                CommandSpec(
                    "stop", "stop", "Pára TUDO: scans, ataques, capturas e tarefas de fundo.",
                    details = "Interruptor de emergência: termina todos os scans, ataques, capturas e spam (WiFi e BLE) de uma vez. Se o BLE tinha suspendido o WiFi, volta a ligá-lo.\n\nUsa quando algo ficou preso ou para parar um ataque depressa.",
                ),
                CommandSpec(
                    "stopscan", "stopscan", "Pára só o scan de redes em curso.",
                    details = "Pára apenas o scan de redes a decorrer (equivale a 'scanap -stop').\n\nAtenção: limpa os resultados do último scan. Para manter a lista de redes, não corras isto depois do scanap.",
                ),
                CommandSpec(
                    "reboot", "reboot", "Reinicia a placa.",
                    details = "Reinício suave (soft restart), sem desligar o cabo. Útil se o firmware ficou instável. A ligação série cai e volta ao fim de alguns segundos.",
                ),
                CommandSpec(
                    "version", "version", "Mostra o nome e a versão do firmware.",
                    details = "Mostra nome, versão e 'flavor' do firmware, data de build, branch/commit git e versão do ESP-IDF.\n\nExemplo de resposta: 'GhostESP v2.2.2 (Revival)'. A app usa esta linha para mostrar a versão no topo.",
                ),
                CommandSpec(
                    "chipinfo", "chipinfo", "Mostra o modelo do chip e as funcionalidades ativas.",
                    details = "Mostra o modelo do SoC, número de cores, funcionalidades e versão do IDF. Em builds com core dumps, mostra também o estado do último crash.\n\nNota: nalguns builds o corpo vem vazio.",
                ),
                CommandSpec(
                    "status", "status", "Resumo do sistema: uptime, memória, WiFi, SD, portal.",
                    details = "Resumo rápido: tempo ligado (uptime), memória livre, estado do WiFi, do cartão SD e do portal. Bom para ver de relance se está tudo bem.",
                ),
                CommandSpec(
                    "identify", "identify", "Confirma que é Ghost ESP (responde GHOSTESP_OK).",
                    details = "Responde sempre com o texto fixo 'GHOSTESP_OK'. Serve para confirmar que a placa é mesmo Ghost ESP — é o que a app envia ao ligar para te mostrar o visto verde no topo.",
                ),
            ),
        ),
        CommandCategory(
            title = "Rede e ligação",
            commands = listOf(
                CommandSpec(
                    "wifistatus", "wifistatus", "Estado da ligação WiFi: SSID, sinal, IP, rede guardada.",
                    details = "Mostra o estado da placa como cliente WiFi (STA): SSID a que está ligada, força do sinal, IP e rede guardada.\n\nUsa depois de 'connect' para confirmar que apanhou IP.",
                ),
                CommandSpec(
                    "connect", "connect", "Liga a placa a uma rede WiFi tua.",
                    details = "Liga a placa a uma rede WiFi tua, como cliente, e guarda as credenciais para reconectar.\n\nEscreve 'nome senha'. Se tiverem espaços, usa aspas.\nExemplo: connect \"Minha Rede\" \"a minha senha\"",
                    argHint = "nome senha",
                ),
                CommandSpec(
                    "disconnect", "disconnect", "Desliga a placa da rede WiFi.",
                    details = "Desliga a placa da rede WiFi a que estava ligada como cliente (STA).",
                ),
                CommandSpec(
                    "ifconfig", "ifconfig", "Mostra IP, máscara, gateway e MAC das interfaces.",
                    details = "Mostra o estado das interfaces (STA, AP e Ethernet): IP, máscara, gateway e endereço MAC de cada uma.",
                ),
                CommandSpec(
                    "ping", "ping", "Envia pings a um host (1-20).",
                    details = "Envia pedidos ICMP echo a um host para ver se responde e a latência.\n\nEscreve o host e, opcional, o nº de pings (1-20; por omissão 4).\nExemplo: ping 192.168.1.1 10",
                    argHint = "host [nº]",
                ),
                CommandSpec(
                    "scanlocal", "scanlocal", "Procura aparelhos na tua rede local.",
                    details = "Descobre aparelhos na tua rede local (impressoras, Chromecasts, PCs...) via mDNS/descoberta.\n\nPrecisa de a placa estar ligada à rede com 'connect' primeiro.",
                ),
                CommandSpec(
                    "scanports", "scanports", "Faz scan de portas a um IP.",
                    details = "Faz scan de portas TCP a um alvo para ver que serviços tem abertos.\n\nEscreve o IP (ou 'local'); podes juntar 'all' ou um intervalo 'início-fim'.\nExemplo: scanports 192.168.1.1 80-443",
                    argHint = "ip",
                ),
                CommandSpec(
                    "webuiap", "webuiap", "Restringe a WebUI aos clientes do AP da placa.",
                    details = "Modo 'só AP' da interface web: quando ligado, a WebUI só aceita clientes ligados ao AP da própria placa (mais seguro).\n\nUsa: on, off, toggle ou status.\nExemplo: webuiap on",
                    argHint = "on|off",
                ),
                CommandSpec(
                    "webauth", "webauth", "Exige login na WebUI.",
                    details = "Exige (ou dispensa) login para entrar na WebUI da placa.\n\nUsa: on, off, toggle ou status.\nExemplo: webauth on",
                    argHint = "on|off",
                ),
            ),
        ),
        CommandCategory(
            title = "Procurar WiFi",
            commands = listOf(
                CommandSpec(
                    "scanap", "scanap", "Procura redes WiFi à volta (só 2,4 GHz).",
                    details = "Procura redes (APs) à volta, só na banda de 2,4 GHz, durante ~5 segundos.\n\nAo terminar, imprime a lista com índice, SSID, BSSID, RSSI (sinal) e canal — a app faz parse disto para a lista tocável. Não precisas de 'list -a' a seguir.",
                ),
                CommandSpec(
                    "scansta", "scansta", "Procura dispositivos ligados às redes.",
                    details = "Salta por canais e regista as 'stations' (telemóveis, portáteis...) associadas a cada rede encontrada.",
                ),
                CommandSpec(
                    "scanall", "scanall", "Scan completo: redes + dispositivos, com resumo.",
                    details = "Scan combinado de redes (APs) e dispositivos (stations) numa só passagem, com um resumo no fim.",
                ),
                CommandSpec(
                    "list -a", "list -a", "Mostra as redes encontradas.",
                    details = "Mostra a lista de redes (APs) do último scan. O scanap já imprime esta lista, por isso normalmente não precisas.\n\nAtenção: fica vazia se correste 'stopscan' entretanto.",
                ),
                CommandSpec(
                    "list -s", "list -s", "Mostra os dispositivos encontrados.",
                    details = "Mostra a lista de dispositivos (stations) encontrados no último scan de stations.",
                ),
                CommandSpec(
                    "select -a", "select -a", "Escolhe uma rede da lista pelo número.",
                    details = "Escolhe uma rede pelo número, para os comandos seguintes (deauth, etc.) atuarem sobre ela.\n\nUsa o número entre [ ] da lista; podes vários: 'select -a 1,3'.\nExemplo: select -a 2. Na app, tocar numa rede faz isto por ti.",
                    argHint = "número",
                ),
                CommandSpec(
                    "wpa3check", "wpa3check", "Verifica WPA3/PMF da rede selecionada (ou de todas).",
                    details = "Verifica a conformidade WPA3 da rede selecionada ('select -a' primeiro). Sem seleção, analisa todas e dá um resumo por rede: se tem WPA3, modo de transição e proteção de frames de gestão (PMF).",
                ),
                CommandSpec(
                    "trackap", "trackap", "Segue o sinal (RSSI) da rede selecionada em tempo real.",
                    details = "Mostra em tempo real a força do sinal (RSSI) da rede selecionada — útil para perceber a direção/distância do AP. Pára com 'stop'.",
                ),
                CommandSpec(
                    "tracksta", "tracksta", "Segue o sinal (RSSI) do dispositivo selecionado.",
                    details = "Igual ao trackap, mas segue o sinal (RSSI) do dispositivo (station) selecionado.",
                ),
            ),
        ),
        CommandCategory(
            title = "Bluetooth",
            commands = listOf(
                CommandSpec(
                    "blescan", "blescan", "Procura aparelhos Bluetooth. Pára com 'blescan -s' ou stop.",
                    details = "Procura aparelhos Bluetooth Low Energy à volta.\n\nTem variantes: -f (Flippers), -ds (detetores de spam), -a (AirTags), -adv (publicidade em bruto), -g (para GATT). Pára com 'blescan -s' ou 'stop'.",
                ),
                CommandSpec(
                    "blescan -s", "blescan -s", "Pára o scan Bluetooth.",
                    details = "Pára o scan BLE a decorrer, incluindo um 'bledetect' ativo. Mantém os resultados já encontrados.",
                ),
                CommandSpec(
                    "bledetect", "bledetect", "Deteta trackers e skimmers (AirTags, Flippers, Tiles...).",
                    details = "Deteta por assinatura trackers, skimmers e beacons: AirTags, Flippers, Tiles, SmartTags, Chipolo, AirPods, Fast Pair e mais.\n\nDepois usa 'bledetect -l' para listar o que encontrou.",
                ),
                CommandSpec(
                    "bledetect -l", "bledetect -l", "Lista o que o bledetect encontrou.",
                    details = "Lista os aparelhos detetados: '[índice] tipo | nome ou MAC | RSSI dBm'. Um '*' marca o que está a ser seguido.",
                ),
                CommandSpec(
                    "listairtags", "listairtags", "Procura AirTags por perto.",
                    details = "Procura e lista AirTags por perto (deteção BLE focada em AirTags).",
                ),
            ),
        ),
        CommandCategory(
            title = "Ataques WiFi",
            note = "só autorizados",
            danger = true,
            commands = listOf(
                CommandSpec(
                    "attack -d", "attack -d", "Deauth: expulsa aparelhos da rede selecionada. Só em redes tuas.",
                    details = "Deauthentication: forja o BSSID do AP selecionado e envia pacotes de desautenticação (normalmente para broadcast), expulsando TODOS os clientes dessa rede enquanto o ataque corre.\n\nFaz 'select -a <n>' primeiro; pára com 'stop'. Só 2,4 GHz; redes com PMF/802.11w ignoram. Só em redes tuas ou com autorização.",
                ),
                CommandSpec(
                    "attack -c", "attack -c", "CSA: força os clientes a mudar de canal, desligando-os.",
                    details = "Channel Switch Announcement: envia beacons forjados com o SSID/BSSID reais do AP e um elemento de mudança de canal (IE 37), levando os clientes a mudar de canal e desligarem-se.\n\nSeleciona o AP primeiro. Só autorizado.",
                ),
                CommandSpec(
                    "attack -a", "attack -a", "Authentication flood: enche o AP de pedidos de autenticação.",
                    details = "Envia em massa frames de autenticação ao AP selecionado para o sobrecarregar.\n\nSeleciona o AP primeiro. Só autorizado.",
                ),
                CommandSpec(
                    "attack -p", "attack -p", "Probe flood: difunde pedidos de probe forjados.",
                    details = "Difunde pedidos de probe forjados em massa, poluindo o ambiente WiFi à volta. Só autorizado.",
                ),
                CommandSpec(
                    "attack -e", "attack -e", "EAPOL logoff: desassocia clientes via EAPOL.",
                    details = "Envia frames EAPOL de logoff para desassociar clientes da rede selecionada.\n\nSeleciona o AP primeiro. Só autorizado.",
                ),
                CommandSpec(
                    "attack -hsd", "attack -hsd", "Deauth + captura de handshake (handshake precisa de SD).",
                    details = "Faz rajadas de deauth e, ao mesmo tempo, captura frames EAPOL para extrair o handshake WPA.\n\nA gravação do handshake precisa de cartão SD (o C3 Super Mini não tem). Só autorizado.",
                ),
                CommandSpec(
                    "beaconspam -r", "beaconspam -r", "Cria redes WiFi falsas com nomes aleatórios.",
                    details = "Emite muitas redes falsas com nomes (SSID) aleatórios, enchendo a lista de redes de quem estiver por perto.\n\nPára com 'stop'. Só para testes autorizados.",
                ),
                CommandSpec(
                    "beaconspam -rr", "beaconspam -rr", "Igual, em modo rickroll.",
                    details = "Igual ao beaconspam -r, mas com nomes no estilo 'rickroll'. Pára com 'stop'.",
                ),
                CommandSpec(
                    "karma start", "karma start", "Responde aos probes dos clientes com SSIDs.",
                    details = "Ataque KARMA: ouve os probes dos clientes (redes que procuram) e responde fingindo ser essas redes, para os atrair.\n\nPára com 'karma stop' ou 'stop'. Só autorizado.",
                ),
                CommandSpec(
                    "pineap", "pineap", "Deteta beacons de WiFi Pineapple à volta.",
                    details = "Deteta beacons típicos de um WiFi Pineapple (ferramenta de ataque) à volta. É deteção/defensivo. Pára com 'pineap -s'.",
                ),
                CommandSpec(
                    "pineap -s", "pineap -s", "Pára a deteção de WiFi Pineapple.",
                    details = "Pára a monitorização de beacons de WiFi Pineapple iniciada com 'pineap'.",
                ),
            ),
        ),
        CommandCategory(
            title = "Ataques Bluetooth",
            note = "só autorizados",
            danger = true,
            commands = listOf(
                CommandSpec(
                    "blespam -apple", "blespam -apple", "Spam de popups de emparelhamento Apple.",
                    details = "Emite publicidade BLE forjada que faz surgir popups de emparelhamento da Apple em iPhones/iPads por perto.\n\nPára com 'blespam -s'. Só autorizado.",
                ),
                CommandSpec(
                    "blespam -google", "blespam -google", "Spam de Google Fast Pair.",
                    details = "Spam de Google Fast Pair: faz surgir popups de emparelhamento em Androids por perto. Pára com 'blespam -s'. Só autorizado.",
                ),
                CommandSpec(
                    "blespam -samsung", "blespam -samsung", "Spam de emparelhamento Samsung.",
                    details = "Spam de emparelhamento específico de aparelhos Samsung. Pára com 'blespam -s'. Só autorizado.",
                ),
                CommandSpec(
                    "blespam -random", "blespam -random", "Spam BLE aleatório.",
                    details = "Emite publicidade BLE aleatória. Pára com 'blespam -s'. Só autorizado.",
                ),
                CommandSpec(
                    "blespam -s", "blespam -s", "Pára o spam Bluetooth.",
                    details = "Pára qualquer spam BLE a decorrer.",
                ),
                CommandSpec(
                    "spoofairtag", "spoofairtag", "Finge ser um AirTag (pára com stopspoof).",
                    details = "Emite a publicidade BLE de um AirTag, fingindo ser um. Pára com 'stopspoof'. Só autorizado.",
                ),
                CommandSpec(
                    "stopspoof", "stopspoof", "Pára o spoofing de AirTag.",
                    details = "Pára o spoofing de AirTag iniciado com 'spoofairtag'.",
                ),
            ),
        ),
        CommandCategory(
            title = "Portais e DNS",
            note = "só testes autorizados",
            danger = true,
            commands = listOf(
                CommandSpec(
                    "startportal", "startportal default", "Cria um portal falso (evil portal) com o portal interno.",
                    details = "Arranca um portal cativo falso (evil portal): cria um AP WiFi com o nome que indicares e serve uma página que pede credenciais a quem se liga.\n\nEsta app usa o portal interno ('default'). Escreve o nome do AP.\nExemplo: startportal default MinhaRede. Só para testes autorizados.",
                    argHint = "nome do AP",
                ),
                CommandSpec(
                    "stopportal", "stopportal", "Desliga o portal ativo.",
                    details = "Desliga o portal cativo ativo e o AP associado.",
                ),
                CommandSpec(
                    "listportals", "listportals", "Lista os portais na flash ou no SD.",
                    details = "Lista os pacotes de portal disponíveis na flash ou no cartão SD.",
                ),
                CommandSpec(
                    "sinkhole start", "sinkhole start", "Arranca o DNS sinkhole (bloqueia domínios).",
                    details = "Arranca um servidor DNS 'sinkhole' que bloqueia domínios (tipo Pi-hole): respostas de domínios da blocklist são anuladas.\n\nPodes carregar blocklists com 'sinkhole download'. Os clientes têm de usar a placa como servidor DNS.",
                ),
                CommandSpec(
                    "sinkhole status", "sinkhole status", "Estado e estatísticas do sinkhole.",
                    details = "Mostra o estado e estatísticas do DNS sinkhole (nº de queries, bloqueios, etc.).",
                ),
                CommandSpec(
                    "sinkhole stop", "sinkhole stop", "Pára o DNS sinkhole.",
                    details = "Pára o servidor DNS sinkhole.",
                ),
            ),
        ),
        CommandCategory(
            title = "Captura de pacotes",
            requires = "Precisa de cartão SD — o ESP32-C3 Super Mini não tem, por isso estes comandos não gravam nada.",
            commands = listOf(
                CommandSpec(
                    "capture -eapol", "capture -eapol", "Grava handshakes WPA (EAPOL).",
                    details = "Grava handshakes WPA (frames EAPOL) para ficheiro PCAP no cartão SD, para analisar/quebrar offline.\n\nPrecisa de cartão SD — o ESP32-C3 Super Mini não tem.",
                ),
                CommandSpec(
                    "capture -raw", "capture -raw", "Grava todo o tráfego em bruto.",
                    details = "Grava todo o tráfego WiFi em bruto para PCAP no SD. Precisa de cartão SD.",
                ),
                CommandSpec(
                    "capture -wps", "capture -wps", "Grava tráfego WPS.",
                    details = "Grava tráfego relacionado com WPS para PCAP no SD. Precisa de cartão SD.",
                ),
                CommandSpec(
                    "capture -pwn", "capture -pwn", "Grava pacotes estilo pwnagotchi.",
                    details = "Grava pacotes no estilo pwnagotchi (handshakes/associações) no SD. Precisa de cartão SD.",
                ),
                CommandSpec(
                    "capture -stop", "capture -stop", "Termina a captura.",
                    details = "Termina a captura a decorrer e fecha o ficheiro no SD.",
                ),
            ),
        ),
        CommandCategory(
            title = "IR · SubGHz · NFC · LoRa · BadUSB · Câmara",
            requires = "Precisa de hardware extra (emissor IR, CC1101, PN532, SX1262, etc.) que o ESP32-C3 Super Mini não tem. Indisponível nesta placa.",
            commands = emptyList(),
        ),
    )

    val macros: List<MacroSpec> = listOf(
        MacroSpec(
            label = "Parar tudo",
            help = "Envia 'stop': pára scans, ataques, capturas e spam.",
            steps = listOf(MacroStep("stop")),
        ),
        MacroSpec(
            label = "Scan BLE 12s",
            help = "Procura Bluetooth durante 12 segundos e pára sozinho.",
            steps = listOf(MacroStep("blescan", 12000), MacroStep("blescan -s")),
        ),
        MacroSpec(
            label = "Deauth da selecionada",
            help = "Faz deauth à rede escolhida. Seleciona uma rede primeiro (stop apagaria a seleção).",
            steps = listOf(MacroStep("attack -d")),
            danger = true,
            needsSelection = true,
        ),
        MacroSpec(
            label = "Rede falsa (rickroll)",
            help = "Arranca beaconspam rickroll. Pára com 'Parar tudo'.",
            steps = listOf(MacroStep("beaconspam -rr")),
            danger = true,
        ),
    )
}
