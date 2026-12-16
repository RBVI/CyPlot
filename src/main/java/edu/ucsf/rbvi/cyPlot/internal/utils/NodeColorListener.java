package edu.ucsf.rbvi.cyPlot.internal.utils;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.cytoscape.model.CyNetwork;
import org.cytoscape.service.util.CyServiceRegistrar;
import org.cytoscape.view.model.CyNetworkView;
import org.cytoscape.view.model.events.UpdateNetworkPresentationEvent;
import org.cytoscape.view.model.events.UpdateNetworkPresentationListener;
import org.cytoscape.work.FinishStatus;
import org.cytoscape.work.ObservableTask;
import org.cytoscape.work.TaskObserver;
import org.cytoscape.work.json.JSONResult;

/**
 * Keeps the node colors of open plots up to date with the network view.
 *
 * This listens for the view being redrawn since changing the default color of a style doesn't
 * cause a ViewChangedEvent. Views are also redrawn for many other reasons, such as panning, so
 * events are combined and we only do something if the colors are different.
 */
public class NodeColorListener implements UpdateNetworkPresentationListener {
	private static final long DELAY_MS = 250;
	// Browsers open asynchronously, so a new plot might not be listed yet
	private static final long OPEN_TIME_MS = 30000;

	// The open plots that have node colors, by the ID of their browser
	private static final Map<String, ColoredPlot> plots = new ConcurrentHashMap<>();

	private final CyServiceRegistrar registrar;
	private final Set<CyNetworkView> pending = ConcurrentHashMap.newKeySet();
	private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread thread = new Thread(r, "cyPlot node colors");
		thread.setDaemon(true);
		return thread;
	});

	public NodeColorListener(final CyServiceRegistrar registrar) {
		this.registrar = registrar;
	}

	/**
	 * Start following the colors of a plot's nodes.
	 *
	 * @param tabID the ID of the plot's browser. This replaces any previous plot with that ID.
	 * @param netView the network view, or null if the points aren't nodes
	 * @return the current colors, in the order of the node table's rows, formatted as JSON, or 
	 * null if there is no view
	 */
	public static String follow(String tabID, CyNetworkView netView) {
		plots.values().removeIf(plot -> plot.netView.get() == null);
		if (netView == null) {
			plots.remove(tabID);
			return null;
		}
		ColoredPlot plot = new ColoredPlot(tabID, netView);
		plots.put(tabID, plot);
		return plot.colors;
	}

	public void shutDown() {
		executor.shutdownNow();
		plots.clear();
	}

	@Override
	public void handleEvent(UpdateNetworkPresentationEvent event) {
		CyNetworkView netView = event.getSource();
		if (plots.values().stream().noneMatch(plot -> plot.netView.get() == netView)) return;
		if (!executor.isShutdown() && pending.add(netView))
			executor.schedule(() -> update(netView), DELAY_MS, TimeUnit.MILLISECONDS);
	}

	private void update(CyNetworkView netView) {
		pending.remove(netView); // First, so that we don't miss any later changes
		for (ColoredPlot plot: plots.values()) {
			if (plot.netView.get() == netView && plot.updateColors(netView))
				ModelUtils.listCyBrowsers(registrar, new SendColors(plot));
		}
	}

	private static class ColoredPlot {
		final String tabID;
		final WeakReference<CyNetworkView> netView;
		final List<Long> nodes; // Rows may be added or removed later, but the points stay the same
		final long created = System.currentTimeMillis();
		private List<String> nodeColors;
		volatile String colors;
		volatile boolean resend = false;

		ColoredPlot(String tabID, CyNetworkView netView) {
			this.tabID = tabID;
			this.netView = new WeakReference<>(netView);
			nodes = new ArrayList<>(netView.getModel().getDefaultNodeTable().getColumn(CyNetwork.SUID).getValues(Long.class));
			updateColors(netView);
		}

		/**
		 * @return true if the page needs the colors
		 */
		final boolean updateColors(CyNetworkView view) {
			List<String> latest = ModelUtils.getNodeColors(view, nodes, nodeColors);
			if (latest.equals(nodeColors) && !resend) return false;
			resend = false;
			nodeColors = latest;
			colors = JSONUtils.toJSArray(latest);
			return true;
		}
	}

	private class SendColors implements TaskObserver {
		final ColoredPlot plot;

		SendColors(final ColoredPlot plot) {
			this.plot = plot;
		}

		@Override
		public void allFinished(FinishStatus status) {}

		@Override
		public void taskFinished(ObservableTask task) {
			JSONResult results = task.getResults(JSONResult.class);
			if (JSONUtils.haveTabID(results.getJSON(), plot.tabID)) {
				if (plots.get(plot.tabID) != plot) return; // It has been replaced
				ModelUtils.sendToCyBrowser(registrar, 
				                           "window.cyPlotSetNodeColors && cyPlotSetNodeColors(" + plot.colors + ")",
				                           plot.tabID, new CheckSent(plot));
			} else if (System.currentTimeMillis() - plot.created > OPEN_TIME_MS) {
				plots.remove(plot.tabID, plot); // The user closed it
			} else {
				plot.resend = true;
			}
		}
	}

	// If the page wasn't ready, try again the next time that the view is redrawn
	private static class CheckSent implements TaskObserver {
		final ColoredPlot plot;

		CheckSent(final ColoredPlot plot) {
			this.plot = plot;
		}

		@Override
		public void allFinished(FinishStatus status) {}

		@Override
		public void taskFinished(ObservableTask task) {
			if (!"ok".equals(task.getResults(String.class)))
				plot.resend = true;
		}
	}
}
