// Runs Blockbench (the web build, headless in Chromium) on the cosmetic models:
//   node tools/models/blockbench.js <blockbench dir> <models dir> <resources dir> [id ...]
// For each <id>.geo.json / <id>.animation.json / <id>.png in <models dir> (written by meshgen.py) it opens the model
// in Blockbench, saves the editable Blockbench project as bbmodel/<id>.bbmodel next to <models dir>, exports it again with
// Blockbench's own Bedrock exporter, and renders the shop icon from Blockbench's viewport. The game files go to
// <resources dir>/assets/nightshade/cosmetic_models/<id>.json and textures/cosmetic/model/<id>.png / <id>_icon.png.
// A .bbmodel that already exists is used as the source instead, so changes made in Blockbench are kept.
const { chromium } = require('playwright');
const http = require('http');
const fs = require('fs');
const path = require('path');

const [bbDir, modelsDir, resDir, ...only] = process.argv.slice(2);
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.png': 'image/png', '.svg': 'image/svg+xml', '.woff2': 'font/woff2', '.webmanifest': 'application/json' };

function serve(root) {
  return new Promise(resolve => {
    const srv = http.createServer((req, res) => {
      const file = path.join(root, decodeURIComponent(req.url.split('?')[0]));
      if (!file.startsWith(root) || !fs.existsSync(file) || fs.statSync(file).isDirectory()) { res.writeHead(404); return res.end(); }
      res.writeHead(200, { 'content-type': TYPES[path.extname(file)] || 'application/octet-stream' });
      fs.createReadStream(file).pipe(res);
    });
    srv.listen(0, '127.0.0.1', () => resolve(srv));
  });
}

(async () => {
  const root = path.resolve(bbDir);
  const srv = await serve(root);
  const browser = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-webgl', '--ignore-gpu-blocklist'] });
  const page = await browser.newPage({ viewport: { width: 1400, height: 900 } });
  page.on('pageerror', e => console.log('blockbench error:', e.message));
  await page.goto(`http://127.0.0.1:${srv.address().port}/index.html`);
  await page.waitForFunction(() => window.Blockbench && window.Formats && Formats.bedrock && window.Codecs && Codecs.bedrock, null, { timeout: 120000 });

  const bbOut = path.join(path.dirname(path.resolve(modelsDir)), 'bbmodel');
  const geoOut = path.join(resDir, 'assets/nightshade/cosmetic_models');
  const texOut = path.join(resDir, 'assets/nightshade/textures/cosmetic/model');
  for (const d of [bbOut, geoOut, texOut]) fs.mkdirSync(d, { recursive: true });

  const ids = only.length ? only : fs.readdirSync(modelsDir).filter(f => f.endsWith('.geo.json')).map(f => f.replace('.geo.json', ''));
  for (const id of ids) {
    const bbFile = path.join(bbOut, id + '.bbmodel');
    const input = fs.existsSync(bbFile)
      ? { bbmodel: fs.readFileSync(bbFile, 'utf8') }
      : {
          geo: JSON.parse(fs.readFileSync(path.join(modelsDir, id + '.geo.json'), 'utf8')),
          anim: fs.readFileSync(path.join(modelsDir, id + '.animation.json'), 'utf8'),
          png: 'data:image/png;base64,' + fs.readFileSync(path.join(modelsDir, id + '.png')).toString('base64'),
        };
    const extra = JSON.parse(fs.readFileSync(path.join(modelsDir, id + '.nightshade.json'), 'utf8'));
    const out = await page.evaluate(async ({ id, input }) => {
      const wait = ms => new Promise(r => setTimeout(r, ms));
      if (window.Project) Project.close?.(true);
      if (input.bbmodel) {
        Codecs.project.load(JSON.parse(input.bbmodel), { path: id + '.bbmodel' });
      } else {
        newProject(Formats.bedrock);
        Codecs.bedrock.parse(input.geo, id + '.geo.json');
        const tex = new Texture({ name: id + '.png' }).fromDataURL(input.png).add(false);
        await wait(300);
        for (const cube of Cube.all) {
          for (const face of Object.values(cube.faces)) if (face.texture !== null) face.texture = tex.uuid;
        }
        AnimationCodec.codecs.bedrock.loadFile({ path: id + '.animation.json', content: input.anim });
      }
      Project.name = id;
      Project.geometry_name = id;
      Canvas.updateAll();
      await wait(300);
      const geo = Codecs.bedrock.compile({ raw: true });
      const anims = AnimationCodec.codecs.bedrock.compileFile(Animation.all).animations;
      const bbmodel = Codecs.project.compile();
      const texture = Texture.all[0].getDataURL();
      // icon: three-quarter view of the whole model, cropped and fitted to 128x96
      const preview = Preview.selected;
      const box = new THREE.Box3().setFromObject(Project.model_3d);
      const c = box.getCenter(new THREE.Vector3());
      const size = box.getSize(new THREE.Vector3()).length();
      preview.setProjectionMode?.(false);
      preview.camera.position.set(c.x + size * 0.75, c.y + size * 0.45, c.z - size * 1.15);
      preview.controls.target.copy(c);
      preview.controls.update();
      await wait(200);
      const icon = await new Promise(res => Screencam.screenshotPreview(preview, { width: 128, height: 96 }, res));
      return { geo, anims, bbmodel, texture, icon };
    }, { id, input });

    const game = { ...out.geo, animations: out.anims, nightshade: extra };
    fs.writeFileSync(path.join(geoOut, id + '.json'), JSON.stringify(game));
    fs.writeFileSync(bbFile, out.bbmodel);
    fs.writeFileSync(path.join(texOut, id + '.png'), Buffer.from(out.texture.split(',')[1], 'base64'));
    if (out.icon) fs.writeFileSync(path.join(texOut, id + '_icon.png'), Buffer.from(out.icon.split(',')[1], 'base64'));
    console.log('blockbench:', id, Object.keys(out.anims).length, 'animations');
  }
  await browser.close();
  srv.close();
})().catch(e => { console.error(e); process.exit(1); });
