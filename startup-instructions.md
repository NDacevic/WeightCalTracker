# Starting the sandbox after a reboot

1. Start **Docker Desktop** and wait until it shows that the engine is running.
2. Open a PowerShell terminal and go to the project folder:
   ```powershell
   cd C:\Diverse\AndroidApps\WeightCalTracker
   ```
3. Start the sandbox:
   ```powershell
   docker compose -f .devcontainer\compose.yaml up -d
   ```
4. Show the editor password, and copy it:
   ```powershell
   docker compose -f .devcontainer\compose.yaml exec dev grep password: /home/dev/.config/code-server/config.yaml
   ```
5. Open <http://localhost:8080> in your browser and enter the password.
6. Click the **Claude icon** on the left. Check that the mode under the message box is **Bypass permissions** or **Auto**.
7. When you are done, stop the sandbox:
   ```powershell
   docker compose -f .devcontainer\compose.yaml down
   ```

To copy the sandbox's work back to Windows, and for everything else, see [.devcontainer/README.md](.devcontainer/README.md).
