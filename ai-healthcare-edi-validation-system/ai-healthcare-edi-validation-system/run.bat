@echo off
cd /d %~dp0
if not exist out mkdir out
javac -d out src\main\java\com\edi\validator\*.java
java -cp out com.edi.validator.Main %*
