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
	final CyServiceRegistrar registrar;
	
	public NodeSelectedListener(final CyServiceRegistrar registrar) {
		this.registrar = registrar;
	}
	
	@Override
	public void handleEvent(SelectedNodesAndEdgesEvent event) {
		CyNetwork network = event.getNetwork();
		for (Plot plot: ModelUtils.getPlots(network)) {
			List<Integer> indices = ModelUtils.getNodeIndices(plot, event.getSelectedNodes());
			// With nothing selected, leave selectedpoints out so that no points are dimmed.
			// Note that selectedpoints is an attribute of the trace, not of the layout.
			String selected = indices.isEmpty() ? null : "selectedpoints: " + indices;
			if (Objects.equals(selected, plot.getSetting("dataExtra"))) continue;
			plot.setSetting("dataExtra", selected);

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

				ModelUtils.openCyBrowser(registrar, plot.getHTML(), plot.getSetting("title"), 
				                         plot.getSetting("tabID"), false);

			} else if (plot.isOpened()) {
				ModelUtils.removePlot(plot); // The user closed it
			}
		}
	}

}
