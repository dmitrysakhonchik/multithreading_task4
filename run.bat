@ECHO OFF
CALL mvn -q clean compile
java -cp .\target\classes com.my.mt.task4.MatriMaxFinder
PAUSE
