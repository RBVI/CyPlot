import {DefaultEditor, GraphSubplotsPanel} from 'react-chart-editor';
import {Children, cloneElement} from 'react';

// The standard editor, without the Subplots tab
export default class CyPlotEditor extends DefaultEditor {
  render() {
    const wrapper = super.render();
    const panels = Children.toArray(wrapper.props.children).filter(panel => panel.type !== GraphSubplotsPanel);
    return cloneElement(wrapper, {}, ...panels);
  }
}
