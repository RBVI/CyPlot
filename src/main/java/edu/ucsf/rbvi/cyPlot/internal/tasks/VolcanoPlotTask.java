package edu.ucsf.rbvi.cyPlot.internal.tasks;

import javax.swing.JFrame;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.simple.parser.ParseException;

import org.cytoscape.application.CyApplicationManager;
import org.cytoscape.command.AvailableCommands;
import org.cytoscape.service.util.CyServiceRegistrar;
import org.cytoscape.view.model.CyNetworkView;
import org.cytoscape.work.AbstractTask;
import org.cytoscape.work.ProvidesTitle;
import org.cytoscape.work.TaskMonitor;
import org.cytoscape.work.Tunable;
import org.cytoscape.work.TunableValidator;
import org.cytoscape.work.util.ListSingleSelection;

import edu.ucsf.rbvi.cyPlot.internal.utils.JSONUtils;
import edu.ucsf.rbvi.cyPlot.internal.utils.JSUtils;
import edu.ucsf.rbvi.cyPlot.internal.utils.ModelUtils;
import edu.ucsf.rbvi.cyPlot.internal.utils.NodeColorListener;
import edu.ucsf.rbvi.cyPlot.internal.utils.Plot;

import org.cytoscape.model.CyColumn;
import org.cytoscape.model.CyNetwork;
import org.cytoscape.model.CyTable;

public class VolcanoPlotTask extends AbstractTask implements TunableValidator {
	
	final CyServiceRegistrar sr;
	@Tunable (description="Fold change column")
	public ListSingleSelection<String> fcCol = null;

	@Tunable (description="p-value column")
	public ListSingleSelection<String> pValueCol = null;
	
	@Tunable (description="Name selection column")
	public ListSingleSelection<String> nameCol = null;
	
	@Tunable (description="Open in plot editor?")
	public boolean editor;

	@Tunable (description="Color points by node color")
	public boolean nodeColors = false;

	// These are strings because Cytoscape doesn't support leaving a number blank
	@Tunable (description="p-value cutoff (optional)",
	          tooltip="Draw a line at this p-value, such as 0.05, and highlight the points past the cutoffs")
	public String pCutoff = "";

	@Tunable (description="Fold change cutoff (optional)",
	          tooltip="Draw lines at plus and minus this value, in the units of the fold change column, and highlight the points past the cutoffs")
	public String fcCutoff = "";

	// Command interface for non-network plots
	@Tunable (description="JSON formatted string of point names", context="nogui")
	public String names = null;

	@Tunable (description="JSON formatted string of fold changes", context="nogui")
	public String fcData = null;

	@Tunable (description="JSON formatted string of pValues", context="nogui")
	public String pValueData = null;

	@Tunable (description="Selection string", context="nogui")
	public String selectionString = null;

	@Tunable (description="Plot title", context="nogui")
	public String title = null;

	@Tunable (description="X Axis Label", context="nogui")
	public String xLabel = null;

	@Tunable (description="Y Axis Label", context="nogui")
	public String yLabel = null;

	public CyApplicationManager appManager;
	public CyNetworkView netView;
	public CyNetwork network;
	public CyTable table;
	public Collection<CyColumn> columns;
	
	public VolcanoPlotTask(final CyServiceRegistrar sr) {
		super();
		this.sr = sr; 
		appManager = sr.getService(CyApplicationManager.class);
		netView = appManager.getCurrentNetworkView();
		if (netView != null) {
			network = netView.getModel();
			table = network.getDefaultNodeTable();
			columns = table.getColumns();
			List<String> headers = ModelUtils.getColOptions(columns, "num");
			List<String> names = ModelUtils.getColOptions(columns, "string");
			fcCol = new ListSingleSelection<>(headers);
			pValueCol = new ListSingleSelection<>(headers);
			nameCol = new ListSingleSelection<>(names);
		}

		editor = true;
	}

	/**
	 * Generate the variables necessary to create a volcano plot in plotly with the cytoscape 
	 * task. Creates and executes a TaskIterator which opens the plot within a cybrowser window. 
	 *
	 * @param monitor the TaskMonitor required for this method by the parent 
	 * AbstractTask class
	 */
	public void run(TaskMonitor monitor) { 
		Map<String, String> fcTraceMap;
		Map<String, String> pvTraceMap;
		Map<String, String> nameMap;
		String idColumn = null;

		// Commands might not have been validated
		String error = getCutoffError();
		if (error != null) {
			monitor.showMessage(TaskMonitor.Level.ERROR, error);
			return;
		}
		Double fcLine = parseCutoff(fcCutoff);
		Double pLine = parseCutoff(pCutoff);
		if (pLine != null)
			pLine = Math.abs(Math.log10(pLine)); // The same scale as the axis. This is never -0.

		// First, we need to determine where we're getting our data
		if (fcData == null) {
			fcTraceMap = new HashMap<>();
			pvTraceMap = new HashMap<>();
			nameMap = new HashMap<>();

			CyColumn fcColumn = table.getColumn(ModelUtils.getTunableSelection(fcCol));
			CyColumn pvColumn = table.getColumn(ModelUtils.getTunableSelection(pValueCol));

			fcTraceMap.put("trace",ModelUtils.colToArray(fcColumn));

			pvTraceMap.put("trace",ModelUtils.colToArrayNegLog(pvColumn));

			if (xLabel == null)
				xLabel = fcColumn.getName();

			if (yLabel == null) {
				yLabel = pvColumn.getName();
				yLabel = "-Log("+yLabel+")";
			}

			if (title == null)
				title = "Volcano Plot for "+xLabel+" vs. "+yLabel;

			if (nameCol != null)
				idColumn = ModelUtils.getTunableSelection(nameCol);

		} else {
			if (pValueData == null) {
				monitor.showMessage(TaskMonitor.Level.ERROR, "'pValueData' is required with 'fcData'");
				return;
			}

			try {
				fcTraceMap = JSONUtils.getMap(fcData);
			} catch (ParseException pe) {
				monitor.showMessage(TaskMonitor.Level.ERROR, "Unable to parse 'fcData' input: "+pe+": "+pe.getPosition());
				return;
			}

			try {
				pvTraceMap = JSONUtils.getMapNegLog(pValueData);
			} catch (ParseException pe) {
				monitor.showMessage(TaskMonitor.Level.ERROR, "Unable to parse 'pValueData' input: "+pe+": "+pe.getPosition());
				return;
			}
		}

		if (names == null) {
			String nameArray = ModelUtils.getNameArray(table, idColumn);
			nameMap = new HashMap<>();
			for (String key: fcTraceMap.keySet()) {
				nameMap.put(key, nameArray);
			}
		} else {
			// First, determine if we've got a JSON string or not
			try {
				nameMap = JSONUtils.getMap(names);
			} catch (ParseException pe) {
				nameMap = new HashMap<>();
				// Maybe not?
				String nameArr = JSONUtils.csvToJSONArray(names);
				for (String key: fcTraceMap.keySet()) {
					nameMap.put(key, nameArr);
				}
			}
		}

		if (title == null)
			title = "Cytoscape Volcano Plot";

		// Each volcano plot gets its own window
		String tabID = ModelUtils.getNewTabID("VolcanoPlot");
		Plot plot = new Plot("scatter", fcTraceMap, pvTraceMap, null, nameMap, selectionString, 
		                     idColumn, title, xLabel, yLabel, "markers", null, null, null, null, 
		                     editor, tabID, tabID, false, false, false);

		if (fcData == null)
			plot.setNodeColors(NodeColorListener.follow(tabID, netView), nodeColors);

		plot.setSetting("layoutExtra", JSUtils.getCutoffLines(fcLine, pLine));
		// Node colors take precedence over highlighting
		if ((fcLine != null || pLine != null) && !(nodeColors && fcData == null))
			plot.setSetting("dataCode", JSUtils.getHighlightCode(fcLine, pLine));

		ModelUtils.openCyBrowser(sr, plot.getHTML(), title, tabID, false);
		if (fcData == null)
			ModelUtils.addPlot(network, plot);
	}

	@Override
	public ValidationState getValidationState(Appendable errMsg) {
		String error = getCutoffError();
		if (error == null)
			return ValidationState.OK;
		try {
			errMsg.append(error);
		} catch (IOException e) {
			// There is nowhere else to report it
		}
		return ValidationState.INVALID;
	}

	/**
	 * @return what is wrong with the cutoffs, or null if they're valid
	 */
	private String getCutoffError() {
		try {
			Double p = parseCutoff(pCutoff);
			if (p != null && !(p > 0 && p <= 1))
				return "The p-value cutoff must be more than 0, and no more than 1";
		} catch (NumberFormatException e) {
			return "The p-value cutoff must be a number: '" + pCutoff + "'";
		}
		try {
			Double fc = parseCutoff(fcCutoff);
			if (fc != null && !(fc > 0 && fc < Double.POSITIVE_INFINITY))
				return "The fold change cutoff must be more than 0";
		} catch (NumberFormatException e) {
			return "The fold change cutoff must be a number: '" + fcCutoff + "'";
		}
		return null;
	}

	private static Double parseCutoff(String cutoff) {
		return cutoff == null || cutoff.trim().isEmpty() ? null : Double.valueOf(cutoff.trim());
	}

	@ProvidesTitle
    public String getTitle() {
        return "Volcano Plot";
    }
}
