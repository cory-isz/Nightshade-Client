// Renders the shop icon for mesh wings (meshwings.py) from Blockbench's viewport, the same way blockbench.js does:
//   node tools/models/meshicon.js <blockbench dir> <texture out dir> <id>=<file.bbmodel> ...
const { chromium } = require('playwright');
const http = require('http'), fs = require('fs'), path = require('path');
const [bbDir, outDir, ...jobs] = process.argv.slice(2);
const T = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json' };
(async () => {
  const root = path.resolve(bbDir);
  const srv = http.createServer((q, r) => { const f = path.join(root, q.url.split('?')[0]); if (!f.startsWith(root) || !fs.existsSync(f) || fs.statSync(f).isDirectory()) { r.writeHead(404); return r.end(); } r.writeHead(200, { 'content-type': T[path.extname(f)] || 'application/octet-stream' }); fs.createReadStream(f).pipe(r); });
  await new Promise(r => srv.listen(0, '127.0.0.1', r));
  const b = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-webgl', '--ignore-gpu-blocklist'] });
  const p = await b.newPage({ viewport: { width: 1400, height: 900 } });
  await p.goto(`http://127.0.0.1:${srv.address().port}/index.html`);
  await p.waitForFunction(() => window.Codecs && Codecs.project && window.Preview, null, { timeout: 120000 });
  for (const job of jobs) {
    const [id, file] = job.split('=');
    const icon = await p.evaluate(async ({ text, id }) => {
      const wait = ms => new Promise(r => setTimeout(r, ms));
      if (window.Project) Project.close?.(true);
      Codecs.project.load(JSON.parse(text), { path: id + '.bbmodel' });
      await wait(500);
      Canvas.updateAll();
      await wait(300);
      const preview = Preview.selected;
      const box = new THREE.Box3().setFromObject(Project.model_3d);
      const c = box.getCenter(new THREE.Vector3());
      const size = box.getSize(new THREE.Vector3()).length();
      preview.setProjectionMode?.(false);
      preview.camera.position.set(c.x + size * 0.75, c.y + size * 0.45, c.z - size * 1.15);
      preview.controls.target.copy(c);
      preview.controls.update();
      await wait(200);
      return await new Promise(res => Screencam.screenshotPreview(preview, { width: 128, height: 96 }, res));
    }, { text: fs.readFileSync(file, 'utf8'), id });
    fs.writeFileSync(path.join(outDir, id + '_icon.png'), Buffer.from(icon.split(',')[1], 'base64'));
    console.log('icon', id);
  }
  await b.close(); srv.close();
})().catch(e => { console.error(e); process.exit(1); });
