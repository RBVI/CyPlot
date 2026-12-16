package edu.ucsf.rbvi.cyPlot.internal.utils;

import java.util.HashMap;
import java.util.Map;

public class Plot {
	private Map<String, String> settings;
	private boolean xVl,yVl;
	private Map<String, Map<String, String>> traceSettings;
	private boolean editor;
	private String nodeColors;
	private boolean colorByNode;
	boolean regression;
	double m,c;
	// Browsers open asynchronously, so a new plot might not be listed yet
	private static final long OPEN_TIME_MS = 30000;
	private final long created = System.currentTimeMillis();
	public Plot(String type,
            Map<String, String> xTraceMap, Map<String, String> yTraceMap, 
            Map<String, String> zTraceMap, Map<String, String> nameTraceMap,
            String selectionString, String nameSelection,
            String title, String xLabel, String yLabel, String mode, 
            String dataExtra, String layoutExtra, String colorscale,
            String scaleLabel, boolean editor, String plotID, String tabID,boolean xValLog,boolean yValLog,boolean regr) {
		settings = new HashMap<>();
		traceSettings = new HashMap<>();
		settings.put("type", type);
		traceSettings.put("xTraceMap", xTraceMap);
		traceSettings.put("yTraceMap", yTraceMap);
		traceSettings.put("zTraceMap", zTraceMap);
		traceSettings.put("nameTraceMap", nameTraceMap);
		settings.put("selectionString", selectionString);
		settings.put("nameSelection", nameSelection);
		settings.put("title", title);
		settings.put("xLabel", xLabel);
		settings.put("yLabel", yLabel);
		settings.put("mode", mode);
		settings.put("dataExtra", dataExtra);
		settings.put("layoutExtra", layoutExtra);
		settings.put("colorscale", colorscale);
		settings.put("scaleLabel", scaleLabel);
		settings.put("plotID", plotID);
		settings.put("tabID", tabID);
		regression=regr;
		xVl=xValLog;
		yVl=yValLog;
		
		this.editor = editor;
	}
	
	public String getHTML() {
		return JSUtils.getXYPlot(settings.get("type"), traceSettings.get("xTraceMap"), 
				traceSettings.get("yTraceMap"), traceSettings.get("zTraceMap"), 
				traceSettings.get("nameTraceMap"), settings.get("selectionString"), 
				settings.get("nameSelection"), settings.get("title"), settings.get("xLabel"), 
				settings.get("yLabel"), settings.get("mode"), settings.get("dataExtra"), 
				settings.get("layoutExtra"), settings.get("colorscale"),
                settings.get("scaleLabel"), editor,xVl,yVl,regression,m,c,
                nodeColors, colorByNode, settings.get("dataCode"));
	}
	
	/**
	 * Provide the colors of the nodes that the points represent.
	 *
	 * @param nodeColors JSON formatted colors, in the order of the points, or null
	 * @param colorByNode if true use them initially, otherwise only offer them in the editor
	 */
	public void setNodeColors(String nodeColors, boolean colorByNode) {
		this.nodeColors = nodeColors;
		this.colorByNode = colorByNode;
	}

	/**
	 * @return true if the plot's browser has had time to open
	 */
	public boolean isOpened() {
		return System.currentTimeMillis() - created > OPEN_TIME_MS;
	}
	
	public void setSetting(String str, String setting) {
		settings.put(str, setting);
	}
	
	public void addExtraSetting(String str, String setting) {
		String old = settings.get(str);
		settings.put(str, (old == null ? "" : old + ", ") + setting);
	}
	
	public void setTraceSetting(String str, Map<String, String> traceSetting) {
		traceSettings.put(str, traceSetting);
	}
	
	public void setEditor(boolean editor) {
		this.editor = editor;
	}
	
	public Map<String, String> getSettings() {
		return settings;
	}
	
	public String getSetting(String setting) {
		return settings.get(setting);
	}
	
	public Map<String, Map<String, String>> getTraceSettings() {
		return traceSettings;
	}
	
	public boolean getEditor() {
		return editor;
	}
}
