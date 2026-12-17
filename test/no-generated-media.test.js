const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const read=f=>fs.readFileSync(f,'utf8');
for(const f of ['NightmareImage.java','RunwayVideo.java','assets/nightmare-images.js','res/xml/network_security_config.xml'])
 assert.equal(fs.existsSync(f),false,f+' removed');
for(const f of ['Studio.java','assets/studio.js','assets/index.html','assets/search.js','assets/narration-visuals.js'])
 assert.doesNotMatch(read(f),/NightmareImage|RunwayVideo|aiGenerate\(|aiSceneUI\(|aiProductionUI\(|localImageSceneUI\(|localImageProductionUI\(|aiTaggedOnly/,f);
const html=read('assets/index.html');
for(const m of html.matchAll(/<script src="([^"]+)"/g))assert.ok(fs.existsSync(path.join('assets',m[1])),m[1]);
assert.match(read('assets/studio.js'),/batchButtons\(\)/);
assert.match(read('assets/studio.js'),/autoProductionUI\(\)/);
assert.match(read('assets/studio.js'),/neuralUI\(\)/);
assert.match(read('AndroidManifest.xml'),/usesCleartextTraffic="false"/);
console.log('Generated media removed; imports, search and narration retained');
