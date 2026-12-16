import React, {Component} from 'react';
import plotly from 'plotly.js/dist/plotly';
import PlotlyEditor from 'react-chart-editor';
import CyPlotEditor from './CyPlotEditor';
import 'react-chart-editor/lib/react-chart-editor.css';
import './index.css';

// Save images at a higher resolution
const config = {editable: true, toImageButtonOptions: {scale: 5}};

class App extends Component {
  constructor(props) {
    super(props);
		// alert("props: "+props.toSource());
		this.dataSources = props.dataSources;
		// alert("dataSources: "+dataSources.toSource());
		if ("dataSourceOptions" in props) {
			this.dataSourceOptions = props.dataSourceOptions;
		} else {
			this.dataSourceOptions = Object.keys(this.dataSources).map(name => ({value: name, label: name}));
		}

    this.state = {data: [], layout: {}, frames: []};
		if ("data" in props) {
    	this.state.data = props.data;
			// alert("data: "+data.toSource());
		}
		if ("layout" in props) {
    	this.state.layout = props.layout;
		}
		if ("frames" in props) {
    	this.state.frames = props.frames;
		}
  }

  render() {
    return (
      <div className="app">
        <PlotlyEditor
          data={this.state.data}
          layout={this.state.layout}
          config={config}
          frames={this.state.frames}
          dataSources={this.dataSources}
          dataSourceOptions={this.dataSourceOptions}
          plotly={plotly}
          onUpdate={(data, layout, frames) => this.setState({data, layout, frames})}
          useResizeHandler
          // debug
          advancedTraceTypeSelector
        >
          <CyPlotEditor />
        </PlotlyEditor>
      </div>
    );
  }
}

export {plotly}; // For updatePlot.js
export default App;
