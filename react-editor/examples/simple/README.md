# Plotly resources for CyPlot

This builds the Javascript and CSS that CyPlot embeds in its plots. It started as the PlotlyEditor simple example.

| Used for | plotly.js | Result |
| --- | --- | --- |
| Plots without the editor | latest (`plotly.js-latest` in package.json) | `js/plotly.min.js` |
| Plots in the editor | last 2.x release (`plotly.js` in package.json) | `js/app.bundle.js`, `css/app.bundle.css` |

react-chart-editor does not support plotly.js 3 or later, because it needs features that were removed there, so the
two versions have to be different. React stays at 18 because it is the last version with a browser (UMD) build.

## Build

```
npm ci
npm run build
```

This writes to `src/main/resources`. Then build CyPlot with maven as usual.

plotly.js is used as released. Earlier versions of CyPlot had to change it to work in the JavaFX browser, but CyBrowser
1.4 and later (Cytoscape 3.11) use Chromium. Saving images from a plot does not work with older versions of CyBrowser.

`src/NodeMarkerColor.js` replaces the editor's marker color control to add the "Node" choice, which uses the
`cyNodeColors` variable that CyPlot puts in the page. `build.mjs` swaps it in, so check it when updating
react-chart-editor.
