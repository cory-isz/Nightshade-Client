# Post the two release embeds: python3 discord.py announce.json changelog.json  (bot token in the Authorization header, never committed)
# Embed colour 9133302, allowed_mentions {"parse": []} so nobody is pinged. Show both drafts to the owner first.
import subprocess, sys
for channel, f in [('1570182354469912736', sys.argv[1]), ('1570182357137498204', sys.argv[2])]:  # #announcements, #changelog
    print(subprocess.run(['curl', '-sS', '-X', 'POST', f'https://discord.com/api/v10/channels/{channel}/messages',
                          '-H', 'Authorization: Bot YOUR_TOKEN', '-H', 'Content-Type: application/json', '--data', f'@{f}'],
                         capture_output=True, text=True).stdout[:200])
