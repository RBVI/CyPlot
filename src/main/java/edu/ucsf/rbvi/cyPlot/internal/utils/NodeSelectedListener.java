package edu.ucsf.rbvi.cyPlot.internal.utils;

import java.util.List;
import java.util.Objects;

import org.cytoscape.model.CyNetwork;
import org.cytoscape.model.events.SelectedNodesAndEdgesEvent;
import org.cytoscape.model.events.SelectedNodesAndEdgesListener;
import org.cytoscape.work.FinishStatus;
import org.cytoscape.work.ObservableTask;
import org.cytoscape.work.TaskObserver;
import org.cytoscape.work.json.JSONResult;
import org.cytoscape.service.util.CyServiceRegistrar;


public class NodeSelectedListener implements SelectedNodesAndEdgesListener {
	// The indices of the points that are selected in a plot
	private static final String SELECTED = "selectedPoints";

	final CyServiceRegistrar registrar;
	
	public NodeSelectedListener(final CyServiceRegistrar registrar) {
		this.registrar = registrar;
	}
	
	@Override
	public void handleEvent(SelectedNodesAndEdgesEvent event) {
		CyNetwork network = event.getNetwork();
		for (Plot plot: ModelUtils.getPlots(network)) {
			List<Integer> indices = ModelUtils.getNodeIndices(plot, event.getSelectedNodes());
			// With nothing selected, use null so that no points are dimmed.
			String selected = indices.isEmpty() ? null : indices.toString();
			if (Objects.equals(selected, plot.getSetting(SELECTED))) continue;
			plot.setSetting(SELECTED, selected);

			ModelUtils.listCyBrowsers(registrar, new CheckCyBrowser(registrar, plot));
		}
	}

	class CheckCyBrowser implements TaskObserver {
		final CyServiceRegistrar registrar;
		final Plot plot;

		CheckCyBrowser(final CyServiceRegistrar registrar, final Plot plot) {
			this.registrar = registrar;
			this.plot = plot;
		}

		@Override
		public void allFinished(FinishStatus status) {}

		@Override
		public void taskFinished(ObservableTask task) {
			JSONResult results = task.getResults(JSONResult.class);
			if (JSONUtils.haveTabID(results.getJSON(), plot.getSetting("tabID"))) {
				String selected = plot.getSetting(SELECTED);
				if ("unknown".equals(selected)) return;
				// Update the open page rather than reloading it, which would lose any changes
				// made in the editor. Always send the latest selection, as tasks may overlap.
				// The page might still be loading, in which case there is no function yet.
				ModelUtils.sendToCyBrowser(registrar, 
				                           "window.cyPlotSelect && cyPlotSelect(" + selected + ")",
				                           plot.getSetting("tabID"), new CheckSent(plot));

			} else if (plot.isOpened()) {
				ModelUtils.removePlot(plot); // The user closed it
			}
		}
	}

	// If the page wasn't ready, make sure that we don't skip the next change
	class CheckSent implements TaskObserver {
		final Plot plot;

		CheckSent(final Plot plot) {
			this.plot = plot;
		}

		@Override
		public void allFinished(FinishStatus status) {}

		@Override
		public void taskFinished(ObservableTask task) {
			if (!"ok".equals(task.getResults(String.class)))
				plot.setSetting(SELECTED, "unknown");
		}
	}

}
