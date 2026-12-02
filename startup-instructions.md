# Starting the sandbox after a reboot

1. Open a PowerShell terminal and go to the project folder:
   ```powershell
   cd C:\Diverse\AndroidApps\WeightCalTracker
   ```
2. Start the sandbox and its editor:
   ```powershell
   powershell -ExecutionPolicy Bypass -File sandbox\start.ps1
   ```
3. Your browser opens <http://localhost:8080>. Enter the password that the script printed.
4. Click the **Claude icon** on the left.
5. When you are done, stop the sandbox:
   ```powershell
   sbx stop weightcal
   ```

Docker Desktop does not need to be running. To work in the terminal instead of the browser, use `sbx run weightcal`.

To copy the sandbox's work back to Windows, and for everything else, see [sandbox/README.md](sandbox/README.md).
