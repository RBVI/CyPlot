package edu.ucsf.rbvi.cyPlot.internal.tasks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JFrame;

import org.cytoscape.application.CyApplicationManager;
import org.cytoscape.command.CommandExecutorTaskFactory;
import org.cytoscape.service.util.CyServiceRegistrar;
import org.cytoscape.view.model.CyNetworkView;
import org.cytoscape.work.AbstractTask;
import org.cytoscape.work.ProvidesTitle;
import org.cytoscape.work.TaskIterator;
import org.cytoscape.work.TaskManager;
import org.cytoscape.work.TaskMonitor;
import org.cytoscape.work.Tunable;
import org.cytoscape.work.util.ListSingleSelection;

import edu.ucsf.rbvi.cyPlot.internal.utils.ModelUtils;
import edu.ucsf.rbvi.cyPlot.internal.utils.JSONUtils;
import edu.ucsf.rbvi.cyPlot.internal.utils.JSUtils;

import org.cytoscape.model.CyColumn;
import org.cytoscape.model.CyNetwork;
import org.cytoscape.model.CyTable;

public class HistogramPlotTask extends AbstractTask {
	
	final CyServiceRegistrar sr;

	
	@Tunable (description="Select Column for Histogram")
	public ListSingleSelection<String> xCol;

	@Tunable (description="Name selection column")
	public ListSingleSelection<String> nameCol;
	
	@Tunable (description="Open in plot editor?")
	public boolean editor;

	// Command interface for non-network plots
	@Tunable (description="JSON formatted string of point names", context="nogui")
	public String names = null;

	@Tunable (description="JSON formatted string of x values", context="nogui")
	public String xValues = null;

	@Tunable (description="JSON formatted string of y values", context="nogui")
	public String yValues = null;

	@Tunable (description="Selection string", context="nogui")
	public String selectionString = null;

	@Tunable (description="Plot title", context="nogui")
	public String title = null;

	@Tunable (description="X Axis Label", context="nogui")
	public String xLabel = null;

	@Tunable (description="Y Axis Label", context="nogui")
	public String yLabel = null;
	@Tunable (description="Convert Y axis values to logarithmic")
	public boolean yValLog;
	
	
	public CyApplicationManager appManager;
	public CyNetworkView netView;
	public CyNetwork network;
	public CyTable table;
	public Collection<CyColumn> columns;
		
	public HistogramPlotTask(final CyServiceRegistrar sr) {
		super();
		this.sr = sr; 
		appManager = sr.getService(CyApplicationManager.class);
		netView = appManager.getCurrentNetworkView();
		
			
			
			if (netView != null) {
				network = netView.getModel();
				table = network.getDefaultNodeTable();
				columns = table.getColumns();
				editor = true;
	
				List<String> headers = ModelUtils.getColOptions(columns, "num");
	
				List<String> names = ModelUtils.getColOptions(columns, "string");
				
					xCol = new ListSingleSelection<>(headers);
										
					nameCol = new ListSingleSelection<>(names);

				
	
			} else {
				xCol = null;
				
				nameCol = null;
			}
		
	}

	/**
	 * Generate the variables necessary to create a bar chart in plotly with the cytoscape 
	 * task. Creates and executes a TaskIterator which opens the plot within a cybrowser window. 
	 *
	 * @param monitor the TaskMonitor required for this method by the parent 
	 * AbstractTask class
	 */
	public void run(TaskMonitor monitor) { 
		TaskManager sTM = sr.getService(TaskManager.class);
		CommandExecutorTaskFactory taskFactory = sr.getService(CommandExecutorTaskFactory.class);

		String xArray;
		String nameArray;
		String idColumn = null;

		// Data provided by the command takes precedence over the network's columns
		if (xValues == null && table != null) {
			CyColumn xColumn = table.getColumn(ModelUtils.getTunableSelection(xCol));
		
			xArray = ModelUtils.colToArray(xColumn);
		
			xLabel = xColumn.getName();
			
			yLabel ="Frequency";

			if (nameCol != null)
				idColumn = ModelUtils.getTunableSelection(nameCol);
			nameArray = ModelUtils.getNameArray(table, idColumn);
		} else if (xValues == null) {
			monitor.showMessage(TaskMonitor.Level.ERROR, "'xValues' is required, unless plotting a column from the current network");
			return;
		} else {
			if (xLabel == null)
				xLabel = "Value";
			if (yLabel == null)
				yLabel = "Frequency";
			xArray = JSONUtils.csvToJSONArray(xValues);
			nameArray = JSONUtils.csvToJSONArray(names);
		}

		String html = JSUtils.getHistogramPlot(xArray, null, yValLog, selectionString, idColumn, nameArray,
		                                  title, xLabel, yLabel, editor);
		Map<String, Object> args = new HashMap<>();		
		args.put("text", html);
		args.put("title", "Histogram Plot");

		TaskIterator ti = taskFactory.createTaskIterator("cybrowser", "dialog", args, null);
		sTM.execute(ti);
	}
	@ProvidesTitle
    public String getTitle() {
        return "Histogram Plot";
    }
}
