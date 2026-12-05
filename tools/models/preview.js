// Renders each .bbmodel in Blockbench on a grey stand-in player, from the front, side and back, into one PNG:
//   node tools/models/preview.js <blockbench dir> <bbmodel dir> <out.png> [id ...]
const { chromium } = require('playwright');
const http = require('http'), fs = require('fs'), path = require('path');
const [bbDir, bbmDir, outFile, ...only] = process.argv.slice(2);
const T = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json' };
(async () => {
  const root = path.resolve(bbDir);
  const srv = http.createServer((q, r) => { const f = path.join(root, q.url.split('?')[0]); if (!fs.existsSync(f) || fs.statSync(f).isDirectory()) { r.writeHead(404); return r.end(); } r.writeHead(200, { 'content-type': T[path.extname(f)] || 'application/octet-stream' }); fs.createReadStream(f).pipe(r); });
  await new Promise(r => srv.listen(0, '127.0.0.1', r));
  const b = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-webgl', '--ignore-gpu-blocklist'] });
  const p = await b.newPage({ viewport: { width: 1400, height: 900 } });
  await p.goto(`http://127.0.0.1:${srv.address().port}/index.html`);
  await p.waitForFunction(() => window.Codecs && Codecs.project && window.Formats && Formats.bedrock, null, { timeout: 120000 });
  const ids = only.length ? only : fs.readdirSync(bbmDir).filter(f => f.endsWith('.bbmodel')).map(f => f.replace('.bbmodel', ''));
  const shots = [];
  for (const id of ids) {
    const imgs = await p.evaluate(async ({ text }) => {
      const wait = ms => new Promise(r => setTimeout(r, ms));
      Codecs.project.load(JSON.parse(text), { path: 'x.bbmodel' });
      await wait(300);
      const pet = !Group.all.some(g => g.origin[1] > 10);
      const stand = new THREE.Group();
      if (!pet) {
        const mat = new THREE.MeshLambertMaterial({ color: 0x8a8f99 });
        const head = new THREE.Mesh(new THREE.BoxGeometry(8, 8, 8), mat); head.position.set(0, 28, 0);
        const body = new THREE.Mesh(new THREE.BoxGeometry(8, 12, 4), mat); body.position.set(0, 18, 0);
        const face = new THREE.Mesh(new THREE.BoxGeometry(4, 1, 0.2), new THREE.MeshLambertMaterial({ color: 0x333333 })); face.position.set(0, 27, -4.1);
        stand.add(head, body, face);
      }
      scene.add(stand);
      const pv = Preview.selected;
      const box = new THREE.Box3().setFromObject(Project.model_3d);
      box.expandByObject(stand);
      const c = box.getCenter(new THREE.Vector3());
      const d = box.getSize(new THREE.Vector3()).length() * 1.3;
      const out = [];
      for (const [x, z] of [[0.35, -1], [1, 0.1], [-0.4, 1]]) {
        pv.camera.position.set(c.x + d * x, c.y + d * 0.3, c.z + d * z);
        pv.controls.target.copy(c);
        pv.controls.update();
        await wait(150);
        out.push(await new Promise(res => Screencam.screenshotPreview(pv, { width: 300, height: 300 }, res)));
      }
      scene.remove(stand);
      return out;
    }, { text: fs.readFileSync(path.join(bbmDir, id + '.bbmodel'), 'utf8') });
    shots.push(imgs);
  }
  const html = `<body style="margin:0;background:#3c3c46">${shots.map(r => `<div style="display:flex">${r.map(s => `<img src="${s}" width=300 height=300>`).join('')}</div>`).join('')}</body>`;
  const q = await b.newPage({ viewport: { width: 900, height: 300 * shots.length } });
  await q.setContent(html);
  await q.screenshot({ path: outFile });
  await b.close(); srv.close();
})();
