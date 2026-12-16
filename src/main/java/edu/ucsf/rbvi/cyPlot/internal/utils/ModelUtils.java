package edu.ucsf.rbvi.cyPlot.internal.utils;

import java.awt.Color;
import java.awt.Paint;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.cytoscape.application.CyApplicationManager;
import org.cytoscape.command.CommandExecutorTaskFactory;
import org.cytoscape.model.CyColumn;
import org.cytoscape.model.CyIdentifiable;
import org.cytoscape.model.CyNetwork;
import org.cytoscape.model.CyNode;
import org.cytoscape.model.CyTable;
import org.cytoscape.service.util.CyServiceRegistrar;
import org.cytoscape.view.model.CyNetworkView;
import org.cytoscape.view.model.View;
import org.cytoscape.view.presentation.property.BasicVisualLexicon;
import org.cytoscape.work.TaskIterator;
import org.cytoscape.work.TaskManager;
import org.cytoscape.work.TaskObserver;
import org.cytoscape.work.util.ListMultipleSelection;
import org.cytoscape.work.util.ListSingleSelection;

public class ModelUtils {
	// The color of points whose node has no color. This is the first color plotly uses.
	private static final String DEFAULT_COLOR = "#1f77b4";
	private static final AtomicInteger tabCount = new AtomicInteger();
	// The open plots for each network. These are used from both task and event threads.
	private static final Map<CyNetwork, List<Plot>> plots = new ConcurrentHashMap<>();
	// For each plot, the index of the point for each node
	private static final Map<Plot, Map<Long, Integer>> nodeIndexLookup = new ConcurrentHashMap<>();
	/**
	 * Get the user selection for a tunable.
	 *
	 * @param tunable the list of options for the user to choose from
	 * @return the value from the list selected by the user
	 */
	public static String getTunableSelection(ListSingleSelection<String> tunable) {
		return tunable.getSelectedValue();
	}
	
	/**
	 * Get the user selection for a tunable.
	 *
	 * @param tunable the list of options for the user to choose from
	 * @return the value from the list selected by the user
	 */
	public static List<String> getTunableSelections(ListMultipleSelection<String> tunable) {
		return tunable.getSelectedValues();
	}
	
	/**
	 * Get a JSON-formatted String of column data from a List of CyColumns. This is generally passed in as the 
	 * dataSources var within JSUtils methods.
	 *
	 * @param columns the List of CyColumns
	 * @return the String of column data formatted as JSON
	 */
	public static String colsToDataSourcesArray(List<CyColumn> columns) {
		StringBuilder builder = new StringBuilder();
		for(int i = 0; i<columns.size(); i++) {
			String oneCol = JSONUtils.toJSValue(columns.get(i).getName()) + " : " + colToArray(columns.get(i));
			if (i != columns.size()-1) {
				builder.append(oneCol + ",");
			}
			else {	
				builder.append(oneCol);
			}
		}
		return builder.toString();
	}
	
	//Returns an array-formatted String of column data depending on the specified data type.
	/**
	 * Get a JSON-formatted String of column data from a single CyColumn.
	 *
	 * @param column the CyColumn in question
	 * @return the String of column data formatted as JSON
	 */
	public static String colToArray(CyColumn column) {
		return JSONUtils.toJSArray(column.getValues(column.getType()));
	}

	//Returns an array-formatted String of column data depending on the specified data type.
	/**
	 * Get a JSON-formatted String of the negative log of column data from a single CyColumn.
	 *
	 * @param column the CyColumn in question
	 * @return the String of column data formatted as JSON
	 */
	public static String colToArrayNegLog(CyColumn column) {
		List<?> pValues = column.getValues(column.getType());
		return JSONUtils.toNegLogJSArray(pValues, JSONUtils.getNegLogCeiling(pValues));
	}

	/**
	 * Get a JSON-formatted String of point names from a column, if there is one.
	 *
	 * @param table the table to get the names from, or null if there is no network
	 * @param columnName the name of the column, or null if no column was selected
	 * @return the String of names formatted as JSON, or "null" if there are no names
	 */
	public static String getNameArray(CyTable table, String columnName) {
		if (table == null || columnName == null) return "null";
		CyColumn column = table.getColumn(columnName);
		return column == null ? "null" : colToArray(column);
	}

	/**
	 * Get the fill colors of nodes in a network view.
	 *
	 * @param netView the network view
	 * @param nodes the SUIDs of the nodes
	 * @param previous the colors to use for nodes that no longer exist, or null
	 * @return the colors, in the order of the nodes
	 */
	public static List<String> getNodeColors(CyNetworkView netView, List<Long> nodes, List<String> previous) {
		CyNetwork network = netView.getModel();
		List<String> colors = new ArrayList<>();
		for (Long suid: nodes) {
			CyNode node = network.getNode(suid);
			View<CyNode> nodeView = node == null ? null : netView.getNodeView(node);
			Paint paint = nodeView == null ? null : nodeView.getVisualProperty(BasicVisualLexicon.NODE_FILL_COLOR);
			if (paint instanceof Color)
				colors.add(String.format("#%06x", ((Color) paint).getRGB() & 0xffffff));
			else
				colors.add(previous == null ? DEFAULT_COLOR : previous.get(colors.size()));
		}
		return colors;
	}

	public static String colToArrayLog(CyColumn column) {
		List<Object> list = column.getValues(column.getType());
		String array = "[";
		for(int i = 0; i<list.size(); i++) {
			String value = "";
			if (list.get(i) != null) {
				if(list.get(i) instanceof Integer) {
					Integer v =  (Integer) list.get(i);
					if (v != 0)
						value = String.valueOf(Math.log10(v));
				}else {
					double v = (Double) list.get(i);
					if (v != 0.0)
						value = String.valueOf(Math.log10(v));
				}
				
			}
			if(i != list.size()-1) {
				array += ("'" + value + "', ");
			}else {
				array += ("'" + value + "']");
			}
		}
		return array;
	}
	
	/**
	 * Get a list of names of either numeric or string-based columns, or a list of all column names in a collection.
	 *
	 * @param columns the Collection of CyColumns
	 * @param type the type of data we want the column to contain, either "string," "num," or "all" (if we do not want
	 * to discriminate)
	 * @return a list of the names of columns with a certain type of value (or a list of all column names within the collection)
	 */
	public static List<String> getColOptions(Collection<CyColumn> columns, String type) {
		if(type.equals("num")) {
			List<String> headers = new ArrayList<>();
			for(CyColumn each : columns) {
				if(!each.getType().isAssignableFrom(String.class) && 
						!each.getType().isAssignableFrom(Boolean.class) &&
						!each.getType().isAssignableFrom(List.class) &&
						!each.getName().equals(CyNetwork.SUID) && 
						!each.getName().equals(CyNetwork.SELECTED)) {
					String header = each.getName();
					headers.add(header);
				}
			}
			return headers;
		} else if(type.equals("string")) {
			List<String> strings = new ArrayList<>();
			for(CyColumn each : columns) {
				if(each.getType().isAssignableFrom(String.class)) {
					String header = each.getName();
					strings.add(header);
				}
			}
			return strings;
		}else if(type.equals("all")) {
			List<String> strings = new ArrayList<>();
			for(CyColumn each : columns) {
				String header = each.getName();
				strings.add(header);
			}
			return strings;
		}else {
			return null;
		}
	}

	public static void listCyBrowsers(CyServiceRegistrar sr, TaskObserver observer) {
		TaskManager sTM = sr.getService(TaskManager.class);
		CommandExecutorTaskFactory taskFactory = sr.getService(CommandExecutorTaskFactory.class);	
		Map<String, Object> args = new HashMap<>();
		TaskIterator ti = taskFactory.createTaskIterator("cybrowser", "list", args, observer);
		sTM.execute(ti);
	}
	public static void openCyBrowser(CyServiceRegistrar sr, String html, String title, String tabID, boolean newTab) {
		TaskManager sTM = sr.getService(TaskManager.class);
		CommandExecutorTaskFactory taskFactory = sr.getService(CommandExecutorTaskFactory.class);	

		Map<String, Object> args = new HashMap<>();
		args.put("text", html);
		args.put("title", title);
		args.put("id", tabID);
		args.put("newTab", newTab);
		
		TaskIterator ti = taskFactory.createTaskIterator("cybrowser", "dialog", args, null);
		sTM.execute(ti);
	}
	
	/**
	 * Get an ID for a browser that isn't shared with any other plot.
	 */
	public static String getNewTabID(String type) {
		return "CyPlot:" + type + ":" + tabCount.incrementAndGet();
	}

	/**
	 * Run a script in an open browser.
	 */
	public static void sendToCyBrowser(CyServiceRegistrar sr, String script, String tabID, TaskObserver observer) {
		TaskManager sTM = sr.getService(TaskManager.class);
		CommandExecutorTaskFactory taskFactory = sr.getService(CommandExecutorTaskFactory.class);

		Map<String, Object> args = new HashMap<>();
		args.put("script", script);
		args.put("id", tabID);

		TaskIterator ti = taskFactory.createTaskIterator("cybrowser", "send", args, observer);
		sTM.execute(ti);
	}

	/**
	 * Register a plot of a network's node table so that its selection follows the network's.
	 *
	 * @param network the network, or null if the plot isn't from a network
	 * @param plot the plot
	 */
	public static void addPlot(CyNetwork network, Plot plot) {
		if (network == null)
			return; // There is no network, so we're not going to be selecting

		// The points are in the order of the column values, which is not the order of getNodeList()
		Map<Long, Integer> lookup = new HashMap<>();
		int ind = 0;
		for (Long suid: network.getDefaultNodeTable().getColumn(CyNetwork.SUID).getValues(Long.class))
			lookup.put(suid, ind++);

		removePlots(plot.getSetting("tabID")); // We're replacing whatever was in this tab
		nodeIndexLookup.put(plot, lookup);
		plots.computeIfAbsent(network, n -> new CopyOnWriteArrayList<>()).add(plot);
	}

	/**
	 * Forget any plots that were shown in a tab.
	 */
	public static void removePlots(String tabID) {
		for (List<Plot> networkPlots: plots.values()) {
			for (Plot plot: networkPlots) {
				if (Objects.equals(plot.getSetting("tabID"), tabID))
					removePlot(plot);
			}
		}
	}

	public static void removePlot(Plot plot) {
		for (List<Plot> networkPlots: plots.values())
			networkPlots.remove(plot);
		nodeIndexLookup.remove(plot);
	}

	/**
	 * Get the indices of the points for a set of nodes. Nodes that were not in the
	 * network when the plot was created are ignored.
	 */
	public static List<Integer> getNodeIndices(Plot plot, Collection<CyNode> selectedNodes) {
		List<Integer> indices = new ArrayList<>();
		Map<Long, Integer> lookup = nodeIndexLookup.get(plot);
		if (lookup == null) return indices;
		for (CyNode node: selectedNodes) {
			Integer index = lookup.get(node.getSUID());
			if (index != null)
				indices.add(index);
		}
		Collections.sort(indices);
		return indices;
	}
	
	public static List<Plot> getPlots(CyNetworkView netView) {
		return getPlots(netView.getModel());
	}
	
	public static List<Plot> getPlots(CyNetwork network) {
		return plots.getOrDefault(network, Collections.emptyList());
	}
}
