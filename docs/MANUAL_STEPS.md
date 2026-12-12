# Steps that need you

## 1. Create the repository (done)
Private repo `TG-Drive`, created empty.

## 2. Create the permanent signing key (once)
This key lets every future version install *over* the old one, which is what makes in-app updates work.
**If you lose it, in-app updates stop working** (you would have to uninstall and reinstall).

1. GitHub repo → **Actions** tab → **Create signing key (run once)** → **Run workflow**.
2. When it finishes, go to the repo's **Releases** page. There is a draft release named
   "TEMP signing secrets - DELETE AFTER USE" with a file `tgdrive-secrets.txt`. Download it.
3. Open the text file. It lists four secrets (name + value). After copying them, **delete that draft release**.
4. Repo → **Settings → Secrets and variables → Actions → New repository secret**, and add all four exactly as listed.
5. **Keep a private backup** of the text file (for example in your password manager), then never share it.

## 3. Get the app
Every push builds the app and publishes it under the repo's **Releases** (not Actions artifacts, so it does not use
up Actions storage). Only the 3 newest releases are kept. Download the `.apk` from the latest release and install it
(allow "Install unknown apps" for your browser/file manager once).
