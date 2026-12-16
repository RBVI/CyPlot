// Build the Javascript resources for CyPlot. Usage: npm ci && npm run build [-- <output dir>]
//
// Plots without the editor use the latest plotly.js. The editor uses the last 2.x release because
// react-chart-editor doesn't support anything later: it depends on transforms and on the
// "src" attributes, which were removed in plotly.js 3 and 4.
import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import * as esbuild from 'esbuild';

const here = path.dirname(fileURLToPath(import.meta.url));
const out = path.resolve(process.argv[2] || path.join(here, '../../../src/main/resources'));
const modules = path.join(here, 'node_modules');

// These are all embedded in script or style elements
function write(file, contents) {
  const closing = file.endsWith('.css') ? '</style' : '</script';
  if (contents.toLowerCase().includes(closing)) throw new Error(`${file} contains ${closing}`);
  fs.mkdirSync(path.dirname(path.join(out, file)), {recursive: true});
  fs.writeFileSync(path.join(out, file), contents);
  console.log(file, contents.length);
}

const copy = (from, to) => write(to, fs.readFileSync(path.join(modules, from), 'utf8'));
copy('plotly.js-latest/plotly.min.js', 'js/plotly.min.js');
copy('react/umd/react.production.min.js', 'js/react.production.min.js');
copy('react-dom/umd/react-dom.production.min.js', 'js/react-dom.production.min.js');

const editor = await esbuild.build({
  entryPoints: [path.join(here, 'src/index.js')],
  bundle: true,
  minify: true,
  write: false,
  outdir: out,
  format: 'iife',
  globalName: 'app',
  target: 'chrome120', // CyBrowser 1.4 and later use Chromium
  legalComments: 'none',
  loader: {'.js': 'jsx'},
  define: {'process.env.NODE_ENV': '"production"', global: 'window'},
  plugins: [{
    name: 'node-marker-color',
    setup(build) {
      // Replace the editor's marker color control with ours, which extends it
      const ours = path.join(here, 'src/NodeMarkerColor.js');
      build.onResolve({filter: /\/MarkerColor$/}, args => args.importer === ours ? undefined : {path: ours});
      build.onLoad({filter: /fields[\\/]MarkerColor\.js$/}, args => {
        const contents = fs.readFileSync(args.path, 'utf8');
        if (!contents.includes('UnconnectedMarkerColor=')) throw new Error('MarkerColor.js has changed');
        return {contents: `${contents}\nexports.UnconnectedMarkerColor = UnconnectedMarkerColor;`};
      });
    },
  }, {
    name: 'global-react',
    setup(build) {
      // Use the same React as the page, which is loaded separately
      build.onResolve({filter: /^react(-dom)?$/}, args => ({path: args.path, namespace: 'global'}));
      build.onLoad({filter: /.*/, namespace: 'global'}, args =>
        ({contents: `module.exports = window.${args.path === 'react' ? 'React' : 'ReactDOM'};`}));
    },
  }],
});
for (const file of editor.outputFiles)
  write(file.path.endsWith('.css') ? 'css/app.bundle.css' : 'js/app.bundle.js', file.text);
