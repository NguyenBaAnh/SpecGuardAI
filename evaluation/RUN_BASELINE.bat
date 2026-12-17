@echo off
cd /d "%~dp0"
python generate.py && python verify_oracles.py && python evaluate.py
pause
