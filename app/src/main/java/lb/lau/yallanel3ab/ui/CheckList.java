package lb.lau.yallanel3ab.ui;

import javafx.scene.control.CheckBox;
import javafx.scene.layout.FlowPane;
import lb.lau.yallanel3ab.model.Option;

import java.util.Collection;
import java.util.List;

/** A group of check boxes for choosing several items (sports, levels, venues...). */
public class CheckList extends FlowPane {

    public CheckList(List<Option> options, Collection<Integer> checkedIds) {
        super(14, 8);
        setOptions(options, checkedIds);
    }

    public void setOptions(List<Option> options, Collection<Integer> checkedIds) {
        getChildren().clear();
        for (Option o : options) {
            CheckBox cb = new CheckBox(o.label());
            cb.setUserData(o.id());
            cb.setSelected(checkedIds.contains(o.id()));
            getChildren().add(cb);
        }
    }

    public List<Integer> checkedIds() {
        return getChildren().stream()
                .map(n -> (CheckBox) n)
                .filter(CheckBox::isSelected)
                .map(cb -> (Integer) cb.getUserData())
                .toList();
    }
}
