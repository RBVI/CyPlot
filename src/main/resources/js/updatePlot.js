// CyPlot calls these in an open page to follow changes in Cytoscape. Unlike loading the
// page again, this keeps the zoom and any changes made in the editor.

function cyPlotGet() {
    var root = document.getElementById('CyPlot');
    var plot = root.classList.contains('js-plotly-plot') ? root : root.querySelector('.js-plotly-plot');
    return plot && plot.data ? plot : null;
}

function cyPlotRestyle(plot, update, traces) {
    var plotly = window.Plotly || app.App.plotly; // The editor has its own
    if (traces.length) plotly.restyle(plot, update, traces);
}

// Show which nodes are selected, given the indices of their points, or null if nothing is selected
function cyPlotSelect(points) {
    var plot = cyPlotGet();
    if (!plot) return 'not ready';

    // Skip traces whose points aren't the nodes, such as ones calculated in the editor
    var traces = [];
    plot.data.forEach(function (trace, i) {
        var values = trace.x || trace.y;
        if (values && (!window.cyNodeColors || values.length === cyNodeColors.length)) traces.push(i);
    });
    cyPlotRestyle(plot, {selectedpoints: [points]}, traces);
    return 'ok';
}

// Change the colors of the nodes. This only affects traces that are colored by node, but
// the editor uses the new colors if the user chooses them later.
function cyPlotSetNodeColors(colors) {
    var plot = cyPlotGet();
    if (!plot) return 'not ready';

    var old = window.cyNodeColors;
    var traces = [];
    plot.data.forEach(function (trace, i) {
        var color = trace.marker && !trace.marker.colorsrc && trace.marker.color;
        if (old && Array.isArray(color) && color.length === old.length &&
            old.every(function (c, j) { return c === color[j]; })) traces.push(i);
    });
    window.cyNodeColors = colors;
    cyPlotRestyle(plot, {'marker.color': [colors]}, traces);
    return 'ok';
}
