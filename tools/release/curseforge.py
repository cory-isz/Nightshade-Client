# Upload one version to CurseForge (one file per Minecraft version): python3 curseforge.py 1.41.0 <jars folder> <changelog.md>
# Needs a CurseForge token in the X-Api-Token header (never commit it).
import json, subprocess, sys, os
ver, jars, changelog = sys.argv[1], sys.argv[2], sys.argv[3]
ids = {'1.21.8': [13620], '1.21.11': [14406], '26.1': [15933, 16021, 16082], '26.2': [16498], '26.3': [17045], '26.4': [17552]}
common = [7499, 9638]  # Fabric, Client
cl = open(changelog).read()
for mc, gv in ids.items():
    meta = {'changelog': cl, 'changelogType': 'markdown', 'displayName': f'Nightshade Client {ver} ({mc})',
            'gameVersions': gv + common, 'releaseType': 'release',
            'relations': {'projects': [{'slug': 'fabric-api', 'type': 'requiredDependency'}]}}
    json.dump(meta, open('cfmeta.json', 'w'))
    r = subprocess.run(['curl', '-sS', '-H', 'X-Api-Token: YOUR_TOKEN', '-F', 'metadata=<cfmeta.json;type=application/json',
                        '-F', f'file=@{os.path.join(jars, f"Nightshade-Client{ver}-{mc}.jar")}',
                        'https://minecraft.curseforge.com/api/projects/1834023/upload-file', '-w', ' HTTP %{http_code}'],
                       capture_output=True, text=True)
    print(mc, r.stdout.strip())
