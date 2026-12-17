# Elysium — Docker Setup & Containerization Guide

This guide covers everything needed to install Docker, build and run the **Elysium** TCP key-value store in a container, connect with the CLI and Monitoring API, verify persistent storage across restarts, and troubleshoot common issues.

---

## 1. Prerequisites & Installation

### System Requirements
* **OS:** Windows 10/11 (64-bit), macOS, or Linux.
* **RAM:** 8 GB minimum recommended for Docker Desktop + WSL 2 on Windows.
* **Hardware Virtualization:** Enabled in BIOS/UEFI.
* **Windows Backend:** WSL 2 (version 2.1.5 or newer recommended).

### Install Docker Desktop (Windows)
1. Enable/update WSL 2 in PowerShell (Run as Administrator):
   ```powershell
   wsl --install
   wsl --update