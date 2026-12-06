// Checks that the game draws a model exactly where Blockbench shows it:
//   node check.js <blockbench dir> <bbmodel dir> <resources dir> <classpath> <id> <time> [anim]
// Blockbench gives every cube corner in its viewport; MeshDump (the game's MeshModel) gives every vertex it draws.
// Positions and texture coordinates must match after the game's y-down, x-mirrored model space is turned back into Blockbench space.
const { chromium } = require('playwright');
const { execFileSync } = require('child_process');
const http = require('http'), fs = require('fs'), path = require('path');
const [bbDir, bbmDir, resDir, cp, id, time, anim] = process.argv.slice(2);
const T = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json' };
(async () => {
  const root = path.resolve(bbDir);
  const srv = http.createServer((q, r) => { const f = path.join(root, q.url.split('?')[0]); if (!fs.existsSync(f) || fs.statSync(f).isDirectory()) { r.writeHead(404); return r.end(); } r.writeHead(200, { 'content-type': T[path.extname(f)] || 'application/octet-stream' }); fs.createReadStream(f).pipe(r); });
  await new Promise(r => srv.listen(0, '127.0.0.1', r));
  const b = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-webgl', '--ignore-gpu-blocklist'] });
  const p = await b.newPage();
  await p.goto(`http://127.0.0.1:${srv.address().port}/index.html`);
  await p.waitForFunction(() => window.Codecs && Codecs.project && window.Formats && Formats.bedrock, null, { timeout: 120000 });
  const bb = await p.evaluate(async ({ text, time, anim }) => {
    Codecs.project.load(JSON.parse(text), { path: 'x.bbmodel' });
    await new Promise(r => setTimeout(r, 300));
    if (anim) {
      Modes.options.animate.select();
      const a = Animation.all.find(x => x.name.endsWith('.' + anim));
      a.select();
      Timeline.setTime(time);
      Animator.preview();
    }
    Project.model_3d.updateMatrixWorld(true);
    const pts = [];
    const v = new THREE.Vector3();
    for (const c of Cube.all) {
      const pos = c.mesh.geometry.attributes.position;
      const uv = c.mesh.geometry.attributes.uv;
      const order = ['east', 'west', 'up', 'down', 'south', 'north']; // Blockbench's vertex order, 4 per face
      for (let i = 0; i < pos.count; i++) {
        if (!c.faces[order[i >> 2]] || c.faces[order[i >> 2]].texture === null) continue; // face switched off
        v.fromBufferAttribute(pos, i).applyMatrix4(c.mesh.matrixWorld);
        pts.push([v.x, v.y, v.z, uv.getX(i), uv.getY(i)]);
      }
    }
    for (const m of (window.Mesh ? Mesh.all : [])) { // Blockbench meshes: every corner of every face
      const pos = m.mesh.geometry.attributes.position;
      const uv = m.mesh.geometry.attributes.uv;
      for (let i = 0; i < pos.count; i++) {
        v.fromBufferAttribute(pos, i).applyMatrix4(m.mesh.matrixWorld);
        pts.push([v.x, v.y, v.z, uv.getX(i), uv.getY(i)]);
      }
    }
    return pts;
  }, { text: fs.readFileSync(path.join(bbmDir, id + '.bbmodel'), 'utf8'), time: +time, anim });
  await b.close(); srv.close();
  const origin = JSON.parse(fs.readFileSync(path.join(resDir, 'assets/nightshade/cosmetic_models', id + '.json'))).nightshade.origin || [0, 24, 0];
  const game = JSON.parse(execFileSync('java', ['-cp', cp, 'MeshDump', id, time, ...(anim ? [anim] : [])], { stdio: ['ignore', 'pipe', 'ignore'] }).toString())
    .map(([x, y, z, u, w]) => [origin[0] - x, origin[1] - y, z + origin[2], u, 1 - w]);
  const key = q => q.slice(0, 3).map(n => Math.round(n * 20)).join(',');
  const set = new Set(bb.map(key));
  const gset = new Set(game.map(key));
  const near = (q, list) => list.some(r => Math.hypot(q[0] - r[0], q[1] - r[1], q[2] - r[2]) < 0.06 && Math.abs(q[3] - r[3]) < 0.002 && Math.abs(q[4] - r[4]) < 0.002);
  const bad = game.filter(q => !near(q, bb));
  const unseen = bb.filter(q => !near(q, game));
  console.log(`${id} t=${time} ${anim || 'rest'}: game ${gset.size} points, blockbench ${set.size}; off ${bad.length}, not drawn ${unseen.length}`);
  if (bad.length) console.log('  e.g. game', bad[0].map(n => n.toFixed(3)).join(' '), ' nearest blockbench', bb.filter(r => Math.hypot(bad[0][0] - r[0], bad[0][1] - r[1], bad[0][2] - r[2]) < 0.06).map(r => r.map(n => n.toFixed(3)).join(' ')).join(' | '));
  process.exit(bad.length || unseen.length ? 1 : 0);
})();
