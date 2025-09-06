@echo off
cd src
echo Compilation du simulateur...
javac BankSimulator.java
if errorlevel 1 (
    echo Erreur de compilation!
    pause
    exit
)

echo Génération de la JavaDoc...
javadoc -d ../doc BankSimulator.java

echo Exécution de la simulation...
java BankSimulator parameters.properties

echo Terminé! Vérifiez les fichiers de résultats.
pause
