package com.example.model

import androidx.compose.ui.graphics.Color

object GameConstants {
    const val VERSION = "beta 0.7.0"
    const val MINIMAP_SCALE = 0.85f
    const val STEP_MS = 1000L / 60L

    // Balance config (exact match to CFG)
    const val RADAR_RANGE = 3000f
    const val COOLDOWN_MS = 300_000L
    const val DAY_FRAMES = 10_800
    const val NIGHT_FRAMES = 10_800
    const val GHOST_P = 0.0000019
    const val ULTRATUMBA_P = 0.20
    const val ULTRATUMBA_FRAMES = 18_000
    const val GHOST_BOOST = 3.0
    const val HUNTER_GOLD = 6000
    const val HUNTER_BASE_P = 0.00002
    const val HUNTER_STEP_P = 0.000005

    const val MISSION_DEADLINE_FRAMES = 3 * (DAY_FRAMES + NIGHT_FRAMES)

    val UPGRADE_CONFIGS = mapOf(
        "sails" to UpgradeSpec("sails", "Velas", "🚩", 6, 550),
        "hull" to UpgradeSpec("hull", "Casco", "🛡️", 8, 330),
        "cannons" to UpgradeSpec("cannons", "Cañón", "💣", 8, 550),
        "blades" to UpgradeSpec("blades", "Navajas de proa", "🔪", 3, 800),
        "resistance" to UpgradeSpec("resistance", "Resistencia", "⛓️", 5, 600)
    )

    // Kraken config
    const val KRAKEN_P1_HP = 1000f
    const val KRAKEN_P2_HP = 3000f
    const val KRAKEN_HEAD_R = 56f
    const val KRAKEN_TENT_DMG1 = 12f
    const val KRAKEN_TENT_DMG2 = 16f
    const val KRAKEN_GRAB_BITE = 60f
    const val KRAKEN_RAM_MIN = 105
    const val KRAKEN_RAM_MAX = 175

    val PORTS: List<PortDef> = listOf(
        PortDef("Desesperanza", 0f, 0f, 110f, "home"),
        PortDef("Cala del Ahogado", 4500f, 3200f, 90f, "small"),
        PortDef("Cala Risueña", -5200f, 1200f, 90f, "small"),
        PortDef("Isla Tortuga", 1200f, -6500f, 110f, "med"),
        PortDef("Puerto Corsario", -3000f, -4800f, 140f, "big"),
        PortDef("Puerto del Fango", 8000f, -1500f, 110f, "med"),
        PortDef("Punta Sangrienta", -9000f, -2000f, 110f, "med"),
        PortDef("Cala de la Viuda", 6000f, 7000f, 90f, "small"),
        PortDef("Port Royal", -7500f, 8500f, 140f, "big"),
        PortDef("Abismo Negro", 12000f, 4000f, 140f, "big"),
        PortDef("El Peñón del Ron", -14000f, -5000f, 90f, "small"),
        PortDef("Cala del Loro", 10000f, -12000f, 110f, "med"),
        PortDef("Puerto del Botín", -11000f, 15000f, 110f, "med"),
        PortDef("Puerto de los Huesos", 20000f, 20000f, 110f, "med"),
        PortDef("Cayo Seco", -22000f, -18000f, 90f, "small"),
        PortDef("Paso de la Muerte", 35000f, -5000f, 110f, "med"),
        PortDef("Cala de la Fortuna", -40000f, 25000f, 110f, "med"),
        PortDef("Puerto de la Calavera", 15000f, -30000f, 140f, "big"),
        PortDef("Bahía de la Tormenta", -25000f, 45000f, 110f, "med"),
        PortDef("Isla del Olvido", 50000f, 50000f, 90f, "small"),
        PortDef("Cabo Fin del Mundo", -60000f, -60000f, 90f, "small")
    )

    val SHIP_SKINS: List<ShipSkin> = listOf(
        ShipSkin("original", "Original", "Estándar", Color(0xFFBDC3C7), 0, "images/sprites/barco-jugador.png", "player"),
        ShipSkin("cobre", "Pirata de Cobre", "Común", Color(0xFFD35400), 10000, "images/skins/barco-pirata-cobre.png", "skin_cobre"),
        ShipSkin("carmesi", "Pirata Carmesí", "Poco Común", Color(0xFFE74C3C), 15000, "images/skins/barco-pirata-carmesi.png", "skin_carmesi"),
        ShipSkin("esmeralda", "Pirata Esmeralda", "Raro", Color(0xFF2ECC71), 22000, "images/skins/barco-pirata-esmeralda.png", "skin_esmeralda"),
        ShipSkin("glacial", "Pirata Glacial", "Raro", Color(0xFF5DADE2), 28000, "images/skins/barco-pirata-glacial.png", "skin_glacial"),
        ShipSkin("volcanico", "Pirata Volcánico", "Épico", Color(0xFFE67E22), 35000, "images/skins/barco-pirata-volcanico.png", "skin_volcanico"),
        ShipSkin("real", "Pirata Real", "Muy Raro", Color(0xFFF39C12), 42000, "images/skins/barco-pirata-real.png", "skin_real", reqBigPort = true),
        ShipSkin("dorado", "Pirata Dorado", "Muy Raro", Color(0xFFF1C40F), 50000, "images/skins/barco-pirata-dorado.png", "skin_dorado", reqBigPort = true),
        ShipSkin("nocturno", "Pirata Nocturno", "Muy Raro", Color(0xFF9B59B6), 55000, "images/skins/barco-pirata-nocturno.png", "skin_nocturno", reqBigPort = true, reqNight = true),
        ShipSkin("espectral", "Pirata Espectral", "Muy Raro", Color(0xFF1ABC9C), 60000, "images/skins/barco-pirata-espectral.png", "skin_espectral", reqBigPort = true, reqNight = true, reqUltratumba = true),
        ShipSkin("fantasma", "Barco Fantasma", "Especial", Color(0xFF2ECC71), 0, "images/skins/barco-fantasma.png", "skin_fantasma", secret = true),
        ShipSkin("kraken", "Azote del Kraken", "Secreto", Color(0xFF8E44AD), 0, "images/skins/barco-azote-kraken-0.png", "skin_kraken", secret = true),
        ShipSkin("abismo", "Navío del Abismo", "Secreto", Color(0xFF2C3E50), 0, "images/skins/barco-navio-abismo.png", "skin_abismo", secret = true)
    )

    val LOAD_TIPS = listOf(
        "⚓ Suelta el ancla para amarrar, excavar o inspeccionar",
        "🛌 Descansa en un puerto para guardar tu partida",
        "🗺️ Toca el minimapa para pausar y marcar un destino",
        "🌙 De noche el mar esconde cosas...",
        "🍾 Sin ron, la tripulación navega más lento",
        "💀 Los naufragios guardan botín... y trampas"
    )

    val PORT_QUOTES = listOf(
        "¡Bienvenido, marinero! El ron aquí no mata... mucho.",
        "¿Has visto ese extraño barco negro? Dicen que no tiene tripulación.",
        "Se rumora que un barco fantasma navega por estas aguas de noche.",
        "El día de hoy está precioso para que te hundan el barco.",
        "No te acerques al Abismo Negro si valoras tu alma.",
        "Vendo mapas, pero todos llevan al mismo lugar: la muerte.",
        "Dicen que El Cazador huele el oro a millas de distancia.",
        "¡Cuidado con las rocas! Se mueven cuando no las miras.",
        "Mi abuelo vio al Fantasma... ahora habla solo con los peces.",
        "Si buscas gloria, vas al lugar equivocado. Aquí solo hay sal.",
        "¿Unas monedas para este viejo lobo de mar?",
        "Asegura tu casco antes de salir, hay mucha piedra suelta.",
        "La Reina ofrece recompensa por los piratas, ¡qué suerte que eres 'comerciante'!",
        "No confíes en nadie que no beba ron.",
        "¡Qué barco tan... pequeño tienes!"
    )

    val POOR_QUOTES = listOf(
        "Somos muy pobres, el mar se llevó hasta nuestras esperanzas.",
        "Dios nos ha abandonado en este rincón del mapa.",
        "Algún día me iré de Desesperanza... si consigo un remo.",
        "El hambre muerde más fuerte que los tiburones.",
        "Otro día sin pescado, otro día de rezos vacíos.",
        "No nos queda ni el orgullo, capitán.",
        "¿Traes pan? ¿O solo vienes a burlarte de nuestra miseria?",
        "Aquí el oro es un mito de viejos borrachos.",
        "Desesperanza es un nombre demasiado optimista para este lugar.",
        "Mis hijos sueñan con ver un barco de verdad.",
        "Nuestras redes solo atrapan algas y tristeza.",
        "No nos mires así, no elegimos nacer en el fango.",
        "La marea sube, pero nuestra suerte solo baja.",
        "¿Tienes un poco de ron para olvidar este agujero?",
        "Moriremos aquí, viendo barcos pasar a lo lejos.",
        "El mar nos dio la espalda y la tierra también.",
        "Ayer comimos algas. Hoy, algas con suerte.",
        "Mi barco se hundió y con él, mi última esperanza.",
        "Dicen que la miseria es temporal. Llevamos tres generaciones aquí.",
        "Si el mar nos quisiera, nos habría tragado ya.",
        "El único tesoro de Desesperanza es que aún respiramos.",
        "Vendí mi anillo de bodas por un pescado. El pescado estaba podrido.",
        "Aquí hasta los peces se van a otros puertos.",
        "Mi abuelo murió esperando un barco con medicinas. Nunca llegó.",
        "Somos tan pobres que El Cazador ni nos mira.",
        "La última vez que vimos oro fue en un sueño. Y era falso.",
        "Si tienes ron, compártelo. Es lo único que nos queda."
    )

    val PORT_ADVICE = listOf(
        "A veces por las noches se ve un extraño barco verde surcando el mar sin hacer ruido.",
        "Dicen que El Cazador huele el oro: si llevas mucho encima, te encontrará.",
        "Los barcos pequeños huyen de ti si te ven fuerte, pero te buscan si te ven herido.",
        "Repara tu casco antes de zarpar: una batalla con el casco roto es una tumba.",
        "El ron se gasta mientras navegas. Si te quedas sin ron, irás a medio gas.",
        "Las islas del tesoro no desaparecen al excavarlas: quedan como islas normales.",
        "Si ves un naufragio, acércate a inspeccionarlo... pero con cuidado, a veces es una trampa.",
        "En los puertos se escuchan rumores. Cuestan 100 de oro, pero algunos valen la pena.",
        "El Fantasma solo aparece de noche. De día, el mar es tuyo.",
        "Los barcos grandes nunca huyen. Si te topas con uno, pelea o muere.",
        "Marca tu destino en el mapa y sigue la flecha dorada. El mar es muy grande para ir a ciegas.",
        "Dicen que bajo el Abismo Negro duerme un tesoro que nadie ha podido sacar.",
        "Nunca confíes en un barco que no se mueve: puede ser un naufragio... o una trampa.",
        "Donde hay gaviotas, hay tierra cerca. Si las ves, busca puerto o isla.",
        "Los barcos medianos te cazarán si te ven con muy poca vida. No les des el gusto."
    )

    val RUMORS = listOf(
        RumorDef("Se ha visto un naufragio cerca de Port Royal. Dicen que el barco iba cargado de oro...", "wreck", "Port Royal"),
        RumorDef("Un barco se hundió junto a Isla Tortuga. Nadie se atreve a acercarse...", "wreck", "Isla Tortuga"),
        RumorDef("Hay un naufragio a la deriva cerca de Puerto del Botín, con la bodega intacta.", "wreck", "Puerto del Botín"),
        RumorDef("Dicen que un galeón se partió en dos cerca de Bahía de la Tormenta.", "wreck", "Bahía de la Tormenta"),
        RumorDef("Juran que hay un tesoro enterrado cerca de Cala del Loro, bajo una palmera torcida.", "fake", "Cala del Loro"),
        RumorDef("Un viejo marinero vio un cofre flotando cerca de Cabo Fin del Mundo.", "fake", "Cabo Fin del Mundo"),
        RumorDef("A veces por las noches se ve un extraño barco verde surcando el mar sin hacer ruido.", null),
        RumorDef("Dicen que El Cazador huele el oro: si llevas mucho encima, te encontrará.", null),
        RumorDef("Si navegas en círculos tres veces seguidas, aparece el Kraken.", null, kraken = true),
        RumorDef("El ron se acaba más rápido si navegas de noche. Mejor duerme en puerto.", null),
        RumorDef("Los barcos pequeños huyen de ti si te ven fuerte, pero te cazan si te ven herido.", null),
        RumorDef("Dicen que bajo el Abismo Negro duerme un tesoro que nadie ha podido sacar.", null),
        RumorDef("Nunca confíes en un barco que no se mueve: puede ser un naufragio... o una trampa.", null),
        RumorDef("Se dice que el Fantasma solo aparece de noche. De día, el mar es tuyo.", null)
    )

    val HUNT_NAMES = listOf("Barbanegra", "El Cuervo", "Marea Roja", "El Silencioso", "Pata de Palo", "La Viuda Negra")
    val PASSENGER_NAMES = listOf("el Capitán Barbarroja", "la hija del gobernador", "el viejo cartógrafo", "la mercader Elena", "el sacerdote del mar")
    val CARGO_ITEMS = listOf("cajas de especias exóticas", "barriles de pólvora fina", "cofres de sedas reales", "lingotes de plata", "ron añejo de contrabando", "cajas de armas reales")
    val TREASURE_ITEMS = listOf("el Ídolo de Oro Maldito", "el Cofre del Capitán Morgan", "la Corona Sumergida", "el Rubí del Abismo", "las Reliquias de Tortuga", "el Cáliz de Esmeraldas")

    val FACE_NAMES = mapOf(1 to "Ases ★", 2 to "Doses", 3 to "Treses", 4 to "Cuatros", 5 to "Cincos", 6 to "Seises")
    val FACE_ICONS = mapOf(1 to "⚀★", 2 to "⚁", 3 to "⚂", 4 to "⚃", 5 to "⚄", 6 to "⚅")
    val PIRATE_TAUNTS = listOf(
        "¡Mis dados nunca mienten, grumete!",
        "¿Seguro que quieres seguir subiendo?",
        "Siento el olor del miedo desde aquí...",
        "¡Ja! En el Holandés Errante jugábamos por almas.",
        "Haz tu jugada antes de que se enfríe el ron.",
        "Tengo buena mano hoy, marinero..."
    )

    val CAPTAIN_COLORS = listOf(
        CaptainColorDef("black", "NEGRO", "♠", Color(0xFF24272C), Color.White, Color(0xFF1C140D)),
        CaptainColorDef("white", "BLANCO", "♢", Color(0xFFEDE6D6), Color(0xFF1C140D), Color(0xFF5D4E37)),
        CaptainColorDef("gray", "GRIS", "♣", Color(0xFF6C757D), Color.White, Color(0xFF495057)),
        CaptainColorDef("red", "ROJO", "♥", Color(0xFFA93226), Color.White, Color(0xFF922B21)),
        CaptainColorDef("blue", "AZUL", "⚓", Color(0xFF2471A3), Color.White, Color(0xFF1B4F72)),
        CaptainColorDef("purple", "MORADO", "☠", Color(0xFF713B83), Color.White, Color(0xFF512E5F))
    )

    val CAPTAIN_TOKENS = listOf(
        CaptainTokenDef("gold", "Oro", "🪙"),
        CaptainTokenDef("silver", "Plata", "🥈"),
        CaptainTokenDef("bronze", "Bronce", "🥉")
    )

    val CAPTAIN_NAMES = listOf("TÚ", "Barbanegra", "La Viuda")
}
