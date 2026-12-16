// Color the points of a volcano plot that are past the cutoffs. Either cutoff can be null.
// The p-value cutoff is on the same -log10 scale as the Y axis.
function cyPlotHighlight(data, fcCutoff, pCutoff) {
    var isNumber = function (value) { return value !== null && value !== '' && isFinite(value); };
    data.forEach(function (trace) {
        var colors = trace.x.map(function (x, i) {
            var y = trace.y[i];
            if (!isNumber(x) || !isNumber(y)) return '#bbbbbb';
            // Allow for rounding, so that a p-value that equals the cutoff is included
            if (pCutoff !== null && Number(y) < pCutoff - 1e-9) return '#bbbbbb';
            if (fcCutoff !== null && Math.abs(x) < fcCutoff - 1e-9) return '#bbbbbb';
            return x > 0 ? '#d62728' : x < 0 ? '#1f77b4' : '#bbbbbb';
        });
        trace.marker = {color: colors};
    });
}
