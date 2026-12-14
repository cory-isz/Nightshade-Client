# Publish one version to Modrinth: python3 modrinth.py 1.41.0 <folder with the 5 jars> <changelog.md>
# Needs a Modrinth token in the Authorization header (add it to the curl call, never commit it).
import json, subprocess, sys, os
ver, jars, changelog = sys.argv[1], sys.argv[2], sys.argv[3]
UA = 'nightshade-release-tool/1.0'; API = 'https://api.modrinth.com/v2'
def curl(*a): return subprocess.run(['curl', '-sS', '-A', UA, *a], capture_output=True, text=True).stdout
if any(v['version_number'] == ver for v in json.loads(curl(f'{API}/project/AHi7cwdN/version'))):
    sys.exit('already on Modrinth')
order = ['1.21.11', '1.21.8', '26.1', '26.2', '26.3', '26.4']  # first one is the primary file
files = [os.path.join(jars, f'Nightshade-Client{ver}-{m}.jar') for m in order]
assert all(os.path.exists(f) for f in files), files
data = {'name': f'Nightshade Client {ver}', 'version_number': ver, 'changelog': open(changelog).read(),
        'dependencies': [{'project_id': 'P7dR8mSH', 'dependency_type': 'required'}],  # Fabric API
        'game_versions': ['1.21.8', '1.21.11', '26.1', '26.1.1', '26.1.2', '26.2', '26.3', '26.4'], 'version_type': 'release',
        'loaders': ['fabric'], 'featured': False, 'project_id': 'AHi7cwdN', 'status': 'listed',
        'file_parts': [f'f{i}' for i in range(5)], 'primary_file': 'f0'}
json.dump(data, open('mr.json', 'w'))
args = ['-X', 'POST', f'{API}/version', '-F', 'data=<mr.json;type=application/json']
for i, p in enumerate(files):
    args += ['-F', f'f{i}=@{p};filename={os.path.basename(p)};type=application/java-archive']
r = json.loads(curl(*args))
print('PUBLISHED' if 'id' in r else 'FAILED', r)
