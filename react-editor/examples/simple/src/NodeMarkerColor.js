import React, {Children, cloneElement, isValidElement} from 'react';
// build.mjs exports the unconnected control, and uses this one in its place
import {UnconnectedMarkerColor} from 'react-chart-editor/lib/components/fields/MarkerColor';
import Field from 'react-chart-editor/lib/components/fields/Field';
import Info from 'react-chart-editor/lib/components/fields/Info';
import RadioBlocks from 'react-chart-editor/lib/components/widgets/RadioBlocks';
import {connectToContainer} from 'react-chart-editor/lib/lib';
import {COLORS} from 'react-chart-editor/lib/lib/constants';

const NODES = 'nodes';
const OPTION = {label: 'Node', value: NODES};

// Keeps pale nodes visible. This must match NODE_COLOR_MARKER in JSUtils.java.
const OUTLINE = {color: '#777777', width: 1};

// CyPlot provides the colors of the nodes if the plot is of a network
const nodeColors = () => window.cyNodeColors;

const usesNodeColors = marker => {
  const colors = nodeColors();
  return Boolean(colors && marker && !marker.colorsrc && Array.isArray(marker.color) &&
    marker.color.length === colors.length && colors.every((color, i) => color === marker.color[i]));
};

// The points have to be the nodes, in the same order
const canUseNodeColors = ({container, fullContainer}) => {
  const colors = nodeColors();
  if (!colors || !container || !fullContainer) return false;
  if (!['scatter', 'scattergl', 'bar'].includes(fullContainer.type)) return false;
  const values = container.x || container.y;
  return Boolean(values) && values.length === colors.length;
};

const addOption = element => {
  if (!isValidElement(element)) return element;
  if (element.type === RadioBlocks) return cloneElement(element, {options: [...element.props.options, OPTION]});
  if (!element.props.children) return element;
  return cloneElement(element, {}, ...Children.toArray(element.props.children).map(addOption));
};

// The standard control, with a choice to color the points by the color of their nodes
class UnconnectedNodeMarkerColor extends UnconnectedMarkerColor {
  constructor(props, context) {
    super(props, context);
    if (usesNodeColors(props.container && props.container.marker))
      this.state = {...this.state, type: NODES, value: {constant: COLORS.mutedBlue, variable: null}};
  }

  setType(type) {
    if (this.state.type === type) return;
    const {marker} = this.props.container;
    const line = (marker && marker.line) || {};
    if (type === NODES) {
      this.setState({type, colorscale: null});
      this.context.updateContainer({
        'marker.color': nodeColors(),
        'marker.colorsrc': null,
        'marker.colorscale': null,
        'marker.showscale': null,
        // Leave any outline that the user has chosen
        ...(line.color || line.width ? {} : {'marker.line.color': OUTLINE.color, 'marker.line.width': OUTLINE.width}),
      });
      return;
    }
    if (this.state.type === NODES && line.color === OUTLINE.color && line.width === OUTLINE.width)
      this.context.updateContainer({'marker.line.color': null, 'marker.line.width': null});
    super.setType(type);
  }

  render() {
    if (this.state.type !== NODES)
      return canUseNodeColors(this.props) ? addOption(super.render()) : super.render();

    const _ = this.context.localize;
    const options = [{label: _('Constant'), value: 'constant'}, {label: _('Variable'), value: 'variable'}, OPTION];
    return (
      <Field {...this.props}>
        <Field>
          <RadioBlocks options={options} activeOption={NODES} onOptionChange={this.setType} />
          <Info>Each point in a trace has the color of its node in Cytoscape.</Info>
        </Field>
      </Field>
    );
  }
}
UnconnectedNodeMarkerColor.displayName = 'UnconnectedNodeMarkerColor';

export default connectToContainer(UnconnectedNodeMarkerColor);
