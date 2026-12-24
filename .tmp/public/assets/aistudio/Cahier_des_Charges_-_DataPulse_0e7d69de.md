# Cahier des Charges (CDC) — DataPulse

> **Objectif :** Recréer et moderniser une application de type *Internet Speed Meter* nommée **DataPulse** pour un **usage strictement personnel** : zéro publicité, zéro tracking, **100 % des fonctionnalités PRO débloquées**, thème **Light uniquement** (sans dark mode) avec **couleurs adaptatives (Material You / Dynamic Color)**, détection automatique de la langue, **notification persistante avec session en cours / Daily / Weekly / Monthly**, et une **empreinte batterie/RAM/cache ultra-faible** car le service tourne quasi en permanence.

---

## 1. Identité & Nom retenu

- **Nom officiel :** **DataPulse**
- **Positionnement :** Utilitaire personnel léger, précis, sans pub et optimisé batterie.
- **Package suggéré :** `com.datapulse.app`

---

## 2. Identité Visuelle & Design System (Couleurs Adaptatives)

- **Thème principal :** **Light uniquement** (pas de dark mode dans le code, aucune logique de switch de thème).
- **Couleurs adaptatives (Dynamic Color / Material You) :**
  - Sur **Android 12+ (`Build.VERSION_CODES.S`)** : utilisation de `dynamicLightColorScheme(context)` qui s'adapte automatiquement au fond d'écran du téléphone.
  - Sur **Android < 12 (fallback)** : palette claire neutre et propre Material 3 (`primary` bleu/sarcelle sobre, fond `#FFFFFF`, surfaces `#F8FAFC`).
- **Direction du Logo :**
  - **Style :** Géométrique, minimaliste et plat, aligné avec tes 3 autres applications.
  - **Forme :** Icône adaptative Android (`foreground` + `background` monochrome/teintable compatible **Themed Icons** d'Android 13+).
  - **Concept :** Une onde / pulsation de débit (`pulse`) formant un flux montant et descendant discret dans un contour circulaire épuré.
  - **Icône de statut (barre de notification Android) :** monochrome blanche vectorielle affichant dynamiquement le débit en temps réel (ex. `124 KB/s` ou `2.4 MB/s`) générée via un `Canvas` optimisé et mis en cache.

---

## 3. Fonctionnalités Complètes (Mode PRO 100 % Débloqué)

### 3.1 Notification Persistante (Cœur de l'app)
Affichage en temps réel, configurable, avec **toutes les métriques demandées** :
- **Vitesse instantanée :** `Download / Upload` (ou vitesse combinée) en `B/s`, `KB/s`, `MB/s` ou `bps/Kbps/Mbps`.
- **Ligne de synthèse multi-périodes :**
  - **Session :** consommation depuis l'activation du réseau / du service (ou selon le choix *grill.me*).
  - **Daily (Jour) :** Mobile + Wi-Fi du jour courant.
  - **Weekly (Semaine) :** Mobile + Wi-Fi des 7 derniers jours (ou semaine calendaire lun-dim).
  - **Monthly (Mois) :** Mobile + Wi-Fi du mois courant (avec barre de progression si une limite est définie).
- **Options PRO intégrées d'office :**
  - Masquer sur l'écran de verrouillage (`Hide Lockscreen Notification`).
  - Afficher la notification **uniquement quand Internet est connecté** (sinon service en veille passive).
  - Action au clic sur la notification (`Notification Tap Action`) : ouvrir l'app, ouvrir une boîte de dialogue rapide (session/jour/mois) ou mettre en pause.
  - Couleur d'accent de la notification (adaptative / système par défaut).
  - Option `Show Up/Down Speed` séparée.

### 3.2 Mesure Download / Upload & Cycle de Vie (*Stop and Exit* / *Clear*)
- **Mesure temps réel Download / Upload :**
  - Lecture des compteurs globaux Android (`TrafficStats.getTotalRxBytes()` / `getTotalTxBytes()` et variantes mobiles/Wi-Fi).
  - Calcul du delta divisé par le temps écoulé pour afficher `↓` (download) et `↑` (upload), avec gestion du reset au reboot (`current < previous`).
- **Comportement à la fermeture de l'app :**
  - **Changement d'app / écran éteint (Recent Apps) :** le *Foreground Service* reste actif et la notification continue d'afficher les métriques.
  - **Action *Stop and Exit* :**
    1. Verrouiller l'état d'arrêt (`isStopping = true`) pour bloquer tout redémarrage par le timer ou `NetworkCallback`.
    2. Annuler la boucle de mesure et désenregistrer les listeners réseau (`ConnectivityManager`).
    3. **Flush final** des octets cumulés en RAM vers la base locale (Room/SQLite).
    4. Appeler `stopForeground(STOP_FOREGROUND_REMOVE)` puis `stopSelf()` pour supprimer immédiatement la notification.
    5. Si déclenché depuis l'UI, appeler `finishAffinity()` pour fermer proprement les écrans.
- **Actions de remise à zéro (*Clear*) :**

| Action | Effet | Données conservées |
| :--- | :--- | :--- |
| **Stop and Exit** | Flush RAM → DB, coupe le polling, retire la notification, arrête le service | Tout l'historique *Daily / Weekly / Monthly* |
| **Clear Session** | Remet à `0` la session active en RAM et dans la notification | Tout l'historique *Daily / Weekly / Monthly* |
| **Clear Stats (Reset)** | Vide les tables d'historique en DB (**avec confirmation obligatoire**) et remet les compteurs à `0` | Le service continue de mesurer si actif |

### 3.3 Écran Principal (Tableau & Historique)
- **Bandeau de synthèse en haut :** 4 cartes compactes (**Session**, **Aujourd'hui**, **7 jours**, **Mois**) avec séparation visuelle `Mobile` / `Wi-Fi` / `Total`.
- **Tableau historique journalier (30 derniers jours et plus) :**
  - Colonnes : `Date` | `Mobile` | `Wi-Fi` | `Total`.
  - Lignes récapitulatives en bas ou épinglées : `Last 7 days`, `Last 30 days`, `This Month`.
- **Menu rapide :** `Préférences`, `Clear Session`, `Clear Stats (Reset)`, `Exporter CSV`, `Stop and Exit`.

### 3.4 Préférences (Toutes les fonctions PRO actives)
- **Unités de vitesse :** Octets (`B/s`) vs Bits (`b/s`).
- **Limite de données mensuelle (Mobile) :** `0 MB` = désactivé ; sinon alerte + barre de progression dans la notification.
- **Heure de début de journée (`Starting Hour of Day`) :** ex. `00:00`, `06:00` ou selon le cycle de ton opérateur.
- **Préférences de notification :** visibilité lockscreen, affichage uniquement si connecté, action au clic, accent couleur.
- **Langue :** **Détection automatique du système** (`System Default` via `AppCompatDelegate` / ressources Android `values`, `values-fr`, `values-en`), sans surcharge inutile.
- **Paramètres avancés :** exclusion/suivi par **SSID Wi-Fi**, gestion des optimisations batterie Android (whitelist Doze), démarrage automatique au boot (`BOOT_COMPLETED`).
- **Zéro module parasite :** pas d'`Allow Ads`, pas de `Buy App`, pas de SDK Billing/AdMob/Firebase.

---

## 4. Architecture Propre (Leçons d'Akandray — Zéro Refactoring Futur)

Pour **ne jamais revivre** le gros refactoring d'Akandray, les règles d'architecture sont imposées **dès le premier commit** et vérifiées en CI.

### 4.1 Règles de Dépendance Strictes
```text
feature  -->  domain  <--  data
   |            ^
   v            |
core (ui / designsystem / util)
```
1. **`domain/` est 100 % Kotlin pur** : zéro import `android.*`, zéro import `androidx.compose.*`, zéro Room/Context.
2. **`core/` ne doit JAMAIS importer `feature/`** (aucune dépendance inversée).
3. **Les ViewModels ne touchent jamais `RoomDatabase` ni les DAO directement** : ils passent uniquement par des interfaces de `domain/repository/` injectées via une **Factory manuelle légère**.
4. **Plafond strict de taille :** **≤ 350 lignes par fichier Kotlin** (marge de sécurité sous la limite de 400).
5. **CI dès le jour 1 :** `.github/workflows/ci.yml` + `scripts/check_architecture.py` (taille des fichiers + frontières d'imports + `./gradlew testDebugUnitTest lintDebug`).

### 4.2 Arborescence Cible
```text
com.datapulse.app/
├── core/
│   ├── designsystem/       # Theme Light + Dynamic Color (Material You), composants
│   ├── locale/             # Détection automatique langue système
│   ├── notification/       # Builder notification + cache d'icônes bitmap de débit
│   └── util/               # Formatters (octets/bits, dates), Clock interface testable
├── domain/
│   ├── model/              # SpeedSample, TrafficBucket, SessionStats, UserSettings
│   ├── repository/         # TrafficRepository, SettingsRepository
│   └── usecase/            # CalculateSpeedUseCase, RollupStatsUseCase, FormatSpeedUseCase
├── data/
│   ├── local/              # Room DB (TrafficDailyEntity, TrafficSessionEntity), DAO
│   ├── prefs/              # DataStore Preferences
│   ├── network/            # TrafficStatsProvider + NetworkCallbackMonitor
│   └── repository/         # Implémentations des interfaces domain
├── service/
│   ├── SpeedMonitorService.kt   # Foreground Service minimaliste (seule pièce persistante)
│   └── BootReceiver.kt          # Relance au démarrage si activé
├── feature/
│   ├── dashboard/          # Écran principal (cartes synthèse + tableau historique)
│   ├── settings/           # Écran préférences PRO
│   └── dialog/             # Dialogue rapide au tap sur la notification
├── di/
│   └── AppContainer.kt     # Injection de dépendances manuelle (zéro couplage dans les VM)
└── MainActivity.kt
```

---

## 5. Optimisation Batterie, RAM & Cache (Priorité Absolue)

1. **Zéro polling inutile quand l'écran est éteint (`ACTION_SCREEN_OFF`)** : pause de la boucle 1 s, reprise à `ACTION_SCREEN_ON` avec calcul exact du delta `TrafficStats`.
2. **Zéro polling sans réseau** : utilisation de `ConnectivityManager.NetworkCallback`.
3. **Flushing Room par batching** : accumulation en mémoire (`Long`), écriture SQLite toutes les **60 s** si trafic actif, au changement de réseau, au changement de jour ou à l'arrêt.
4. **Cache d'icônes de notification** : réutilisation de `Bitmap` / comparaison de `lastRenderedLabel`, zéro appel `notify()` inutile.
5. **Source de mesure fiable (`TrafficStats` + `NetworkStatsManager`)** : gestion du reset au reboot (`current < previous`) et interface `Clock` pour `Starting Hour of Day`.
6. **Aucune fuite mémoire** : `CoroutineScope(SupervisorJob() + Dispatchers.Default)` annulé dans `onDestroy()`.

---

## 6. Checklist "grill.me" — Questions restantes à trancher

1. **Définition exacte de "Session" :** **(A)** au démarrage du service/téléphone, **(B)** à chaque changement Wi-Fi ↔ Mobile, ou **(C)** bouton manuel ?
2. **Définition de "Weekly" :** **7 derniers jours glissants** (`Last 7 days`) ou **semaine calendaire** (lundi → dimanche) ?
3. **Granularité de l'historique :** 30 jours, 90 jours ou illimité ?
4. **Format de la notification :** 2 lignes compactes (`Speed: 120 KB/s ↓100 ↑20` + `S: 12 MB | D: 64 MB | W: 375 MB | M: 1.2 GB`) ou vue dépliée détaillée ?
5. **Distribution / signature :** APK locale uniquement (`minSdk 26` / `targetSdk 35`) ?