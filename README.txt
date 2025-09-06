================================================================================
TRAVAIL FINAL - MODÉLISATION ET SIMULATION STOCHASTIQUE
Master 1 SIR - Année 2024-2025
Professeur: M. Mamadou THIONGANE - FST-UCAD
Étudiant: [Votre Nom]
Date de remise: 03 septembre 2025
================================================================================

DESCRIPTION DU PROJET
================================================================================

Ce projet implémente un simulateur à événements discrets d'une succursale 
bancaire avec deux types de clients et deux types d'employés:

- Clients A: sans rendez-vous (arrivent selon processus Poisson)
- Clients B: avec rendez-vous programmés
- Employés C: caissiers (servent uniquement clients A)  
- Employés D: conseillers (servent A et B, priorité aux RDV)

La simulation estime les temps d'attente moyens sur 1000 jours.

CONTENU DU PROJET
================================================================================

src/
├── BankSimulator.java      # Simulateur principal (2000+ lignes)
└── parameters.properties   # Configuration des paramètres

doc/                        # Documentation JavaDoc (générée automatiquement)
results/                    # Fichiers CSV de résultats (générés par simulation)
├── waits_A.csv            # Temps d'attente individuels clients A
├── waits_B.csv            # Temps d'attente individuels clients B
└── results_summary.csv     # Statistiques agrégées par jour

COMPILATION ET EXÉCUTION
================================================================================

MÉTHODE 1: Ligne de commande
----------------------------
cd src
javac BankSimulator.java
java BankSimulator parameters.properties

MÉTHODE 2: Avec VSCode
---------------------
1. Ouvrir le dossier projet dans VSCode
2. Installer "Extension Pack for Java"
3. Ouvrir BankSimulator.java
4. Cliquer "Run" au-dessus de la méthode main()

MÉTHODE 3: Génération JavaDoc
----------------------------
javadoc -d ../doc BankSimulator.java

PARAMÈTRES DE SIMULATION
================================================================================

Configuration par défaut (selon énoncé):
- Périodes: 10h-12h, 12h-14h, 14h-16h
- Employés: [3,4,3] caissiers, [2,3,3] conseillers par période
- Taux arrivée A: [20,35,28] clients/heure par période
- Services A: LogNormale(μ=200s, σ=60s)
- Services B: LogNormale(μ=20min, σ=8min)
- Retards RDV: Normale(μ=100s, σ=90s)
- No-show: 5%
- 1000 jours simulés

Modifier parameters.properties pour changer la configuration.

RÉSULTATS ATTENDUS
================================================================================

Temps d'exécution: 1-3 minutes (selon machine)
Fichiers générés automatiquement:
- 3 fichiers CSV avec ~25000-30000 clients traités total
- Documentation HTML complète

Résultats typiques:
- Clients A: 2-6 minutes d'attente moyenne
- Clients B: 1-3 minutes d'attente moyenne
- Période 2 (12h-14h): attentes les plus élevées (taux 35/h)

ARCHITECTURE LOGICIELLE
================================================================================

Classes principales:
- BankSimulator: Moteur principal de simulation
- Event: Événements avec priorité temporelle
- CustomerA/CustomerB: Types de clients
- CashierC/AdvisorD: Types d'employés
- DayStatistics: Collecte statistiques journalières

Événements gérés:
- A_ARRIVAL: Arrivée client sans RDV
- B_ARRIVAL: Arrivée client avec RDV
- SERVICE_END: Fin de service
- PERIOD_CHANGE: Changement de période (12h, 14h)
- BANK_CLOSE: Fermeture (16h)

VALIDATION ET TESTS
================================================================================

Le simulateur respecte toutes les spécifications:
✓ Processus Poisson pour arrivées clients A
✓ Lois lognormales pour durées de service  
✓ Loi normale pour retards aux RDV
✓ Règles de priorité des conseillers
✓ Gestion des changements de personnel par période
✓ Conservation des clients après fermeture

DÉPANNAGE
================================================================================

PROBLÈME: "java.io.FileNotFoundException: parameters.properties"
SOLUTION: Vérifier que le fichier est dans le même dossier que BankSimulator.class

PROBLÈME: "OutOfMemoryError"  
SOLUTION: Réduire nDays dans parameters.properties ou augmenter heap Java

PROBLÈME: Pas de fichiers CSV générés
SOLUTION: Vérifier permissions d'écriture dans le dossier

PROBLÈME: Résultats incohérents
SOLUTION: Changer la graine aléatoire (seed) dans parameters.properties

UTILISATION DANS LE RAPPORT
================================================================================

1. Exécuter la simulation complète
2. Noter les temps d'attente moyens affichés
3. Utiliser waits_A.csv et waits_B.csv pour histogrammes
4. Analyser results_summary.csv pour variabilité journalière
5. Inclure captures d'écran de la documentation JavaDoc

CONTACT ET SOUMISSION
================================================================================

Projet à soumettre par email à: madamou.thiongane@ucad.edu.sn
Deadline: 03 septembre 2025

Inclure:
- Code source complet avec JavaDoc
- Fichiers de résultats CSV
- Rapport PDF avec analyse des résultats
- Ce fichier README.txt

================================================================================
Fin du README - Bonne simulation !
================================================================================