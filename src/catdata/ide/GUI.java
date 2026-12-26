package catdata.ide;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.GridLayout;
import java.awt.Menu;
import java.awt.MenuBar;
import java.awt.MenuItem;
import java.awt.MenuShortcut;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.FileWriter;
import java.io.FilenameFilter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Vector;
import java.util.function.Function;

import javax.swing.ComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileFilter;

import catdata.Pair;
import catdata.TemporaryFiles;
import catdata.Unit;
import catdata.Util;
import catdata.cql.CqlTester;
import catdata.cql.easik.EasikCql;
import catdata.cql.exp.CqlEnv;
import catdata.cql.gui.CqlCodeEditor;
import catdata.cql.gui.WarehouseUI;
import catdata.ide.IdeOptions.IdeOption;
import catdata.nested.NraViewer;
import easik.Easik;
import easik.ui.ApplicationFrame;
import easik.ui.JUtils;
import easik.ui.menu.FileSaveAction;
import easik.ui.menu.popup.ImportSketchAction;
import gnu.trove.map.hash.THashMap;

public class GUI extends JPanel {
  private static final long serialVersionUID = 1L;

  public static Pair<CqlEnv, String> getCurrent() {
    CodeEditor<?, ?, ?> c = getSelectedEditor();
    if (c == null || c.lang() != Language.CQL) {
      return null;
    }
    CqlCodeEditor e = (CqlCodeEditor) c;
    return new Pair<>(e.last_env, e.title);
  }

  public static final JTabbedPane editors = new JTabbedPane();

  public static JFrame topFrame;

  private static CodeEditor<?, ?, ?> getSelectedEditor() {
    int i = editors.getSelectedIndex();
    if (i == -1) {
      return null;
    }
    return (CodeEditor<?, ?, ?>) editors.getComponentAt(i);
  }

  @SuppressWarnings({})
  public static Pair<JPanel, MenuBar> makeGUI(JFrame frame) {
    topFrame = frame;

    MenuBar menuBar = new MenuBar();

    Menu fileMenu = makeFileMenu();

    Menu editMenu = makeEditMenu();

    Menu toolsMenu = makesToolsMenu();

    Menu helpMenu = new Menu("Help");
    MenuItem aboutItem = new MenuItem("Help");
    helpMenu.add(aboutItem);
    aboutItem.addActionListener(e -> IdeOptions.showAbout());

    menuBar.add(fileMenu);
    menuBar.add(editMenu);
    menuBar.add(toolsMenu);

    Menu cqlMenu = populateCql();

    menuBar.add(cqlMenu);

    // Menu legacyMenu = new Menu("Legacy");
    // Menu fqlMenu = new Menu("FQL");
    // Menu fqlppMenu = new Menu("FQL++");
    //	    Menu oplMenu = new Menu("OPL");
    //	    Menu fpqlMenu = new Menu("FPQL");
    // legacyMenu.add(fqlMenu);
    // legacyMenu.add(fqlppMenu);
    //	    legacyMenu.add(oplMenu);
    //	    legacyMenu.add(fpqlMenu);
    // MenuItem optionsItem2 = new MenuItem("Legacy options");
    // legacyMenu.add(optionsItem2);
    // optionsItem2.addActionListener(e -> DefunctGlobalOptions.showOptions());

    // menuBar.add(legacyMenu);

    menuBar.add(helpMenu);

    JPanel pan = new JPanel();

    pan.setLayout(new BorderLayout());

    JPanel toolBar = makeToolBar();

    pan.add(toolBar, BorderLayout.PAGE_START);
    pan.add(editors, BorderLayout.CENTER);

    return new Pair<>(pan, menuBar);
  }

  @SuppressWarnings("deprecation")
  private static Menu makeFileMenu() {
    Menu fileMenu = new Menu("File");

    MenuItem openItem = new MenuItem("Open");
    MenuItem saveItem = new MenuItem("Save");
    MenuItem saveAsItem = new MenuItem("Save As");
    MenuItem saveAllItem = new MenuItem("Save All");
    MenuItem closeItem = new MenuItem("Close");
    MenuItem exitItem = new MenuItem("Quit");

    Map<Language, MenuItem> newItems = new THashMap<>();
    for (Language l : Language.values0()) {
      if (l.toString().contains(" ")) {
        continue;
      }
      if (l.toString().contains("MPL")) {
        continue;
      }
      if (l.toString().contains("EASIK")) {
        continue;
      }
      MenuItem newItem = new MenuItem("New " + l);
      fileMenu.add(newItem);
      newItems.put(l, newItem);
      newItem.addActionListener((ActionEvent e) -> newAction(null, "", l));
    }

    fileMenu.add(openItem);
    // fileMenu.add(openItem2);
    fileMenu.add(saveItem);
    fileMenu.add(saveAsItem);
    fileMenu.add(saveAllItem);
    fileMenu.add(closeItem);
    fileMenu.add(exitItem);

    closeItem.addActionListener(e -> closeAction());
    saveAsItem.addActionListener(e -> saveAsActionAlternate(getSelectedEditor()));

    KeyStroke ctrlS =
        KeyStroke.getKeyStroke(KeyEvent.VK_S, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut s = new MenuShortcut(ctrlS.getKeyCode());
    saveItem.setShortcut(s);

    // TODO cql why doesn't shift mask work? order?
    MenuShortcut sA = new MenuShortcut(ctrlS.getKeyCode(), true);
    saveAllItem.setShortcut(sA);
    saveAllItem.addActionListener(e -> saveAllAction());

    KeyStroke ctrlQ =
        KeyStroke.getKeyStroke(KeyEvent.VK_Q, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut q = new MenuShortcut(ctrlQ.getKeyCode());
    exitItem.setShortcut(q);

    KeyStroke ctrlW =
        KeyStroke.getKeyStroke(KeyEvent.VK_W, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    //	    KeyStroke commandW = KeyStroke.getKeyStroke(KeyEvent.VK_W, InputEvent.META_DOWN_MASK);
    MenuShortcut c = new MenuShortcut(ctrlW.getKeyCode());
    closeItem.setShortcut(c);

    openItem.addActionListener(e -> openActionAlternate());

    saveItem.addActionListener(e -> saveAction());

    exitItem.addActionListener(e -> exitAction());

    KeyStroke ctrlN =
        KeyStroke.getKeyStroke(KeyEvent.VK_N, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut n = new MenuShortcut(ctrlN.getKeyCode());
    newItems.get(Language.getDefault()).setShortcut(n);
    KeyStroke ctrlO =
        KeyStroke.getKeyStroke(KeyEvent.VK_O, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut o = new MenuShortcut(ctrlO.getKeyCode());
    openItem.setShortcut(o);
    return fileMenu;
  }

  @SuppressWarnings("deprecation")
  private static Menu makesToolsMenu() {

    Menu toolsMenu = new Menu("Tools");

    MenuItem optionsItem = new MenuItem("Options");
    toolsMenu.add(optionsItem);
    optionsItem.addActionListener(e -> IdeOptions.showOptions());

    MenuItem shredItem = new MenuItem("NR Shredder");
    toolsMenu.add(shredItem);
    shredItem.addActionListener(x -> new NraViewer());

    MenuItem easikItem = new MenuItem("EASIK");
    toolsMenu.add(easikItem);
    easikItem.addActionListener(x -> easik.Easik.main(new String[0], getEasik()));

    // MenuItem validator = new MenuItem("SQL Validator");
    // toolsMenu.add(validator);
    // validator.addActionListener(x -> SqlValidatorUI.show());

    MenuItem wh = new MenuItem("Warehousing");
    toolsMenu.add(wh);
    wh.addActionListener(x -> WarehouseUI.show());

    //		MenuItem wh2 = new MenuItem("ConexusDB");
    //		toolsMenu.add(wh2);
    //		wh2.addActionListener(x -> ConexusDB.show());

    //		MenuItem wh3 = new MenuItem("Excelerator");
    //		toolsMenu.add(wh3);
    //		wh3.addActionListener(x -> new Excelerator().showIt());

    /*
     * MenuItem wh4 = new MenuItem("Wellview Upgrade Calculator");
     * toolsMenu.add(wh4); wh4.addActionListener(x -> { JFileChooser chooser = new
     * JFileChooser(); chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
     * int returnVal = chooser.showOpenDialog(null); if (returnVal !=
     * JFileChooser.APPROVE_OPTION) { return; }
     *
     * String f = chooser.getSelectedFile().getAbsolutePath(); if (f == null)
     * return; String xxx = ""; try { xxx = WellviewUpgrader.go(f); } catch
     * (Exception ex) { ex.printStackTrace(); xxx = "# " + ex.getMessage(); }
     * newAction(null, xxx, Language.getDefault()); });
     */

    return toolsMenu;
  }

  //run on event dispatch thread?
  private static Function<ApplicationFrame,JComboBox> getEasik() {
	return (tthis) -> {
		var toCqlButton = tthis.toCqlButton;
		var fromCqlButton = tthis.fromCqlButton;
		  if (GUI.topFrame == null) {
		      toCqlButton.setEnabled(false);
		    }
		    toCqlButton.addActionListener(x -> {
		      // the document is written to a temporary copy for CQL, deleted once it has been read
		      Path selFile = null;
		      try {
		        selFile = TemporaryFiles.file("cql_easik", Language.CQL.fileExtension());
		        FileSaveAction.saveFileCql(tthis.getOverview(), selFile.toFile());
		        String str = GuiUtil.readFile(selFile.toFile());
		        if (str == null) {
		          return;
		        }
		        GUI.newAction(tthis.getOverview().getDocInfo().getName(), EasikCql.easikToCql(str), Language.CQL);
		        GUI.topFrame.toFront();
		        GUI.topFrame.requestFocus();
		      } catch (IOException e1) {
		        e1.printStackTrace();
		        JOptionPane.showMessageDialog(null, "Error, could not create temporary file to transfer to CQL");
		      } finally {
		        TemporaryFiles.delete(selFile);
		      }
		    });

		    if (GUI.topFrame == null) {
		      fromCqlButton.setEnabled(false);
		    }
		    fromCqlButton.addActionListener(x -> {
		      // the transfer goes through a temporary copy, deleted once it has been read; the document
		      // opened from it has no file of its own
		      Path selFile = null;
		      try {
		        Pair<CqlEnv, String> p = GUI.getCurrent();
		        if (p == null) {
		          return;
		        } else if (p.first == null) {
		          JOptionPane.showMessageDialog(null, "Please run the CQL program first");
		          return;
		        }
		        Set<String> warnings = new HashSet<>();
		        String str = EasikCql.cqlToEasik(p.first, p.second, warnings);
		        selFile = TemporaryFiles.file("cql_easik", "easik", str);
		        if (!warnings.isEmpty()) {
		          JOptionPane.showMessageDialog(null,
		              new CodeTextPanel("CQL to EASIK warnings", Util.sep(warnings, "\n")));
		        }
		        tthis.getOverview().openOverviewCopy(selFile.toFile());
		      } catch (IOException e1) {
		        e1.printStackTrace();
		        JOptionPane.showMessageDialog(null, "Error, could not create temporary file to transfer from CQL");
		      } finally {
		        TemporaryFiles.delete(selFile);
		      }
		    });

		    List<Example> l = new LinkedList<>();
		    l.addAll(Examples.getExamples(Language.EASIK));
		    l.addAll(Examples.getExamples(Language.SKETCH));
		    JComboBox<Example> box = new JComboBox<>(l.toArray(new Example[0]));
		    box.setSelectedIndex(-1);
		    box.addActionListener((ActionEvent e) -> {
		      Example ex = (Example) box.getSelectedItem();
		      boolean proceed = true;
		      if (tthis.getOverview().getDirty()) {
		        proceed = JUtils.confirmLoss(tthis);
		      }
		      if (!proceed) {
		        return;
		      }
		      // a temporary copy of the example, deleted once it has been read; a document opened from it has
		      // no file of its own
		      Path selFile = null;
		      try {
		        selFile = TemporaryFiles.file("cql_easik", ex.lang().fileExtension(), ex.getText());
		        if (ex.lang().equals(Language.EASIK)) {
		          tthis.getOverview().openOverviewCopy(selFile.toFile());
		        } else if (ex.lang().equals(Language.SKETCH)) {
		          new ImportSketchAction(tthis._popupPosition, tthis._overview).actionPerformed0(selFile.toFile());
		        }
		      } catch (IOException e1) {
		        e1.printStackTrace();
		        JOptionPane.showMessageDialog(null, "Error, could not create temporary file for example");
		      } finally {
		        TemporaryFiles.delete(selFile);
		      }
		    });
		    return box;
	};
}

  @SuppressWarnings("deprecation")
  private static Menu makeEditMenu() {
    Menu editMenu = new Menu("Edit");
    MenuItem findItem = new MenuItem("Find/Replace");
    editMenu.add(findItem);
    MenuItem gotoItem = new MenuItem("Goto Line");
    editMenu.add(gotoItem);

    MenuItem gotoDef = new MenuItem("Goto Definition");
    editMenu.add(gotoDef);
    KeyStroke ctrlShiftR =
        KeyStroke.getKeyStroke(KeyEvent.VK_R, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut fx = new MenuShortcut(ctrlShiftR.getKeyCode(), true);
    gotoDef.setShortcut(fx);
    gotoDef.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.showGotoDialog();
          }
        });

    KeyStroke ctrlF =
        KeyStroke.getKeyStroke(KeyEvent.VK_F, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut f = new MenuShortcut(ctrlF.getKeyCode());
    findItem.setShortcut(f);

    MenuItem copy = new MenuItem("Copy");
    copy.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.topArea.copy();
          }
        });
    KeyStroke ctrlC =
        KeyStroke.getKeyStroke(KeyEvent.VK_C, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut cc = new MenuShortcut(ctrlC.getKeyCode());
    copy.setShortcut(cc);
    editMenu.add(copy);

    MenuItem rtf = new MenuItem("Copy as RTF");
    editMenu.add(rtf);
    rtf.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.copyAsRtf();
          }
        });

    MenuItem cut = new MenuItem("Cut");
    cut.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.topArea.cut();
          }
        });
    KeyStroke ctrlX =
        KeyStroke.getKeyStroke(KeyEvent.VK_X, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut cx = new MenuShortcut(ctrlX.getKeyCode());
    cut.setShortcut(cx);
    editMenu.add(cut);

    MenuItem paste = new MenuItem("Paste");
    cut.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.topArea.paste();
          }
        });
    KeyStroke ctrlV =
        KeyStroke.getKeyStroke(KeyEvent.VK_V, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut cv = new MenuShortcut(ctrlV.getKeyCode());
    paste.setShortcut(cv);
    editMenu.add(paste);

    MenuItem undo = new MenuItem("Undo");
    undo.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.topArea.undoLastAction();
          }
        });
    KeyStroke ctrlZ =
        KeyStroke.getKeyStroke(KeyEvent.VK_Z, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut z = new MenuShortcut(ctrlZ.getKeyCode());
    undo.setShortcut(z);
    editMenu.add(undo);

    MenuItem redo = new MenuItem("Redo");
    redo.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.topArea.redoLastAction();
          }
        });
    KeyStroke ctrlShiftZ =
        KeyStroke.getKeyStroke(KeyEvent.VK_Z, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
    MenuShortcut sz = new MenuShortcut(ctrlShiftZ.getKeyCode(), true);
    redo.setShortcut(sz);
    editMenu.add(redo);

    MenuItem back = new MenuItem("Back");
    back.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.backAction();
          }
        });
    editMenu.add(back);

    MenuItem fwd = new MenuItem("Forward");
    fwd.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.fwdAction();
          }
        });
    editMenu.add(fwd);

    MenuItem fall = new MenuItem("Fold All");
    editMenu.add(fall);
    fall.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.foldAll(true);
          }
        });

    MenuItem uall = new MenuItem("Unfold All");
    editMenu.add(uall);
    uall.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.foldAll(false);
          }
        });

    findItem.addActionListener(
        e -> {
          delay();
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.replaceAction();
          }
        });

    gotoItem.addActionListener(
        e -> {
          delay();
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.gotoLine();
          }
        });

    /*
     * MenuItem clear = new MenuItem("Refresh Outline"); editMenu.add(clear);
     * clear.addActionListener(x -> { CodeEditor<?, ?, ?> ed = getSelectedEditor();
     * if (ed != null) { ed.doUpdate(); } });
     */

    return editMenu;
  }

  public static class ComboBoxFullMenu<E> extends JComboBox<E> {

    public ComboBoxFullMenu(E[] items) {
      super(items);
      addActionListener(this);
    }

    public ComboBoxFullMenu(Vector<E> items) {
      super(items);
      addActionListener(this);
    }

    public ComboBoxFullMenu(ComboBoxModel<E> aModel) {
      super(aModel);
      addActionListener(this);
    }

    @Override
    public Dimension getPreferredSize() {
      Dimension dim = super.getPreferredSize();
      // if ( !layingOut ) {
      dim.width = 40 + dim.width;
      // }
      return dim;
    }
  }

  private static JPanel makeToolBar() {
    JPanel toolBar = new JPanel(new GridLayout(1, 9));

    // JButton helpb = new JButton("Help");
    // helpb.addActionListener(e -> IdeOptions.showAbout());

    JButton compileB = new JButton("Run");
    compileB.addActionListener(
        e -> {
          CodeEditor<?, ?, ?> ed =
              (CodeEditor<?, ?, ?>) editors.getComponentAt(editors.getSelectedIndex());
          if (ed != null) {
            ed.runAction();
          }
        });

    /*
     * JButton abortB = new JButton("Stop"); abortB.addActionListener(e -> {
     * CodeEditor<?, ?, ?> ed = (CodeEditor<?, ?, ?>)
     * editors.getComponentAt(editors.getSelectedIndex()); if (ed != null) {
     * ed.abortAction(); } });
     */

    /*
     * JButton deployB = new JButton("Deploy"); deployB.addActionListener(e -> {
     * CodeEditor ed = (CodeEditor)
     * editors.getComponentAt(editors.getSelectedIndex()); if (ed != null) {
     * ed.deployAction(); } });
     */

    JButton new_button = new JButton("New");
    new_button.addActionListener(e -> newAction(null, "", Language.getDefault()));

    JButton save_button = new JButton("Save");
    save_button.addActionListener(e -> saveAction());

    JButton open_button = new JButton("Open");
    open_button.addActionListener(e -> openActionAlternate());

    JButton optionsb = new JButton("Options");
    optionsb.addActionListener(e -> IdeOptions.showOptions());

    CardLayout cl = new CardLayout();
    JPanel boxPanel = new JPanel(cl);
    @SuppressWarnings("rawtypes")
    JComboBox allBox = new ComboBoxFullMenu<>(Examples.filterBy(Language.getDefault().toString()));
    allBox.setSelectedIndex(-1);
    allBox.addActionListener(x -> doExample((Example) allBox.getSelectedItem()));

    boxPanel.add(allBox, Language.getDefault().prefix());
    cl.show(boxPanel, Language.getDefault().prefix());

    JPanel p = new JPanel(new GridLayout(1, 2));
    JButton back = new JButton("<");
    back.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.backAction();
          }
        });

    JButton fwd = new JButton(">");
    fwd.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.fwdAction();
          }
        });

    toolBar.add(compileB);
    // toolBar.add(abortB);
    toolBar.add(new_button);
    toolBar.add(open_button);
    toolBar.add(save_button);

    p.add(back);
    p.add(fwd);

    // toolBar.add(deployB);
    toolBar.add(optionsb);
    toolBar.add(p);

    toolBar.add(new JLabel("Example:", SwingConstants.RIGHT));
    toolBar.add(boxPanel);
    return toolBar;
  }

  private static Menu populateCql() {
    Menu menu = new Menu("CQL");
    MenuItem st = new MenuItem("Self-Test");
    st.addActionListener(x -> CqlTester.doSelfTestGui());
    menu.add(st);

    MenuItem ih = new MenuItem("Emit HTML");
    ih.addActionListener(
        x -> {
          CodeEditor<?, ?, ?> c = getSelectedEditor();
          if (c == null) { 
            return;
          }
          if (c instanceof CqlCodeEditor) {
            CqlCodeEditor a = (CqlCodeEditor) c;
            a.emitDoc();
          }
        });
    menu.add(ih);

    MenuItem formatItem = new MenuItem("Code Format");
    menu.add(formatItem);
    formatItem.addActionListener(x -> formatActionCql());

   

    MenuItem runItem = new MenuItem("Run");
    menu.add(runItem);
    runItem.addActionListener(
        e -> {
          CodeEditor<?, ?, ?> ed = getSelectedEditor();
          if (ed != null) {
            ed.runAction();
          }
        });

    KeyStroke ctrlR =
        KeyStroke.getKeyStroke(KeyEvent.VK_R, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());

    MenuShortcut q2 = new MenuShortcut(ctrlR.getKeyCode());
    runItem.setShortcut(q2);

    // MenuItem abortItem = new MenuItem("Stop");
    // toolsMenu.add(abortItem);
    // abortItem.addActionListener(e -> abortAction());

    //		MenuItem deployItem = new MenuItem("Deploy");
    ///		menu.add(deployItem);
    //		deployItem.addActionListener(e -> deployAction());

    return menu;
  }

  private static void doExample(Example e) {
    // int i = untitled_count;
    if (e == null) {
      return;
    }
    if (e.lang().equals(Language.EASIK)) {
      // a temporary copy of the example, deleted once it has been read; the document opened from it
      // has no file of its own
      Path file = null;
      try {
        file = TemporaryFiles.file("easik_", "", e.getText());
        Easik.getInstance().getFrame().getOverview().openOverviewCopy(file.toFile());
        return;
      } catch (Exception ex) {
        ex.printStackTrace();
      } finally {
        TemporaryFiles.delete(file);
      }
    }

    newAction(
        e.toString().trim(),
        e.getText().replace("\r", ""),
        e.lang()); 
  }

  

  private static Unit deInc(CodeEditor<?, ?, ?> c) {
    c.close();
    dirty.remove(c.id);
    keys.remove(c.id);
    files.remove(c.id);
    titles.remove(c.id);
    editors.remove(c);
    return Unit.unit;
  }

  private static void closeAction() {
    delay();
    CodeEditor<?, ?, ?> c = getSelectedEditor();
    if (c == null || c.abortBecauseDirty()) {
      return;
    }
    c.close();
    deInc(c);
  }

  public static void exitAction() {
    delay();
    int i = 0;
    for (Integer x : keys.keySet()) {
      if (dirty.get(x).equals(true)) {
        i++;
      }
    }
    if (i == 0) {
      System.exit(0);
    }
    int choice =
        JOptionPane.showOptionDialog(
            null,
            i + " documents have unsaved changes - exit?",
            "Exit?",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.PLAIN_MESSAGE,
            null,
            new Object[] {"Yes", "No"},
            "No");
    if (choice == JOptionPane.NO_OPTION) {
      return;
    }
    System.exit(0);
  }

  private static void saveAllAction() {
    int select = editors.getSelectedIndex();
    for (int index = 0; index < editors.getTabCount(); index++) {
      CodeEditor<?, ?, ?> e = (CodeEditor<?, ?, ?>) editors.getComponentAt(index);
      editors.setSelectedIndex(index);
      int id = e.id;
      File f = files.get(id);
      if (f != null) {
        String s = e.getText();
        doSave(f, s, id);
      } else {
        saveAsActionAlternate(e);
      }
    }
    if (select >= 0 && select < editors.getTabCount()) {
      editors.setSelectedIndex(select);
    }
  }

  private static void saveAction() {
    CodeEditor<?, ?, ?> e = getSelectedEditor();
    if (e == null) {
      return;
    }
    File f = files.get(e.id);
    if (f == null) {
      saveAsActionAlternate(e);
    } else {
      delay();
      doSave(f, e.getText(), e.id);
    }
  }

  private static void doSave(File f, String s, Integer id) {
    s = s.replace("\r", "");
    try (FileWriter fw = new FileWriter(f)) {
      fw.write(s);
      fw.flush();
      setDirty(id, false);
    } catch (Exception e) {
      e.printStackTrace();
      JOptionPane.showMessageDialog(null, "Could not save to " + f);
    }
  }

  public static class Filter extends FileFilter {

    final Language l;

    public Filter(Language l) {
      Util.assertNotNull(l);
      this.l = l;
    }

    @Override
    public boolean accept(File f) {
      return f.getName().endsWith("." + l.fileExtension()) || f.isDirectory();
    }

    @Override
    public String getDescription() {
      return l + " files (*." + l.fileExtension() + ")";
    }
  }

  /*
   * private static class AllFilter extends FileFilter {
   *
   * @Override public boolean accept(File f) { for (Language l :
   * Language.values()) { if (f.getName().endsWith("." + l.fileExtension())) {
   * return true; } }
   *
   * return f.isDirectory(); }
   *
   * @Override public String getDescription() { return "All CatData Files"; } }
   */
  public static class AllNameFilter implements FilenameFilter {

    @Override
    public boolean accept(File dir, String name) {
      for (Language l : Language.values()) {
        if (name.endsWith("." + l.fileExtension())) {
          return true;
        }
      }
      return false;
    }

    public static String getAllString() {
      List<String> l = new LinkedList<>();
      for (Language lang : Language.values()) {
        l.add("*." + lang.fileExtension());
      }
      return Util.sep(l, ";");
    }
  }

  // TODO cql file chooser does not bold the selectable files on mac see
  // http://stackoverflow.com/questions/15016176/jfilechooser-showsavedialog-all-files-greyed-out

  private static synchronized void doOpen(File f, Language lang) {
    String s = GuiUtil.readFile(f.getAbsolutePath());
    if (s == null) {
      return;
    }
    if (lang.equals(Language.EASIK)) {
      Easik.getInstance().getFrame().getOverview().openOverview(f);
      return;
    } else if (lang.equals(Language.SKETCH)) {
      new ImportSketchAction(new Point(0, 0), Easik.getInstance().getFrame().getOverview())
          .actionPerformed0(f);
      return;
    }
    Integer i = newAction(f.getName(), s, lang);
    files.put(i, f);
  }

  // One dialog for Open and Save, so each starts in the folder the other
  // last used (a FileDialog keeps the directory the user picked).
  private static FileDialog fileDialog;

  private static FileDialog getFileDialog(int mode) {
    if (fileDialog == null) {
      fileDialog = new FileDialog((Dialog) null);
      fileDialog.setDirectory(
          IdeOptions.theCurrentOptions.getFile(IdeOption.FILE_PATH).getAbsolutePath());
    }
    fileDialog.setMode(mode);
    return fileDialog;
  }

  private static FileDialog getOpenDialog() {
    FileDialog d = getFileDialog(FileDialog.LOAD);
    d.setTitle("Open");
    d.setFile(AllNameFilter.getAllString());
    d.setFilenameFilter(new AllNameFilter());
    d.setMultipleMode(true);
    return d;
  }

  private static FileDialog getSaveDialog(Language lang) {
    FileDialog d = getFileDialog(FileDialog.SAVE);
    d.setTitle("Save");
    d.setFile("*." + lang.fileExtension());
    d.setFilenameFilter(null);
    d.setMultipleMode(false);
    return d;
  }

  public static void openAction(File... fs0) {
    List<File> fs = new ArrayList<>(Arrays.asList(fs0));
    for (File f : fs) {
      for (Language l : Language.values()) {
        if (f.getAbsolutePath().endsWith("." + l.fileExtension())) {
          doOpen(f, l);
          break; // bc of Fred, now two .cqls
        }
      }
    }
  }

  private static void openActionAlternate() {
    // delay();
    FileDialog jfc = getOpenDialog();
    jfc.setVisible(true);
    openAction(jfc.getFiles());
  }

  private static void saveAsActionAlternate(CodeEditor<?, ?, ?> e) {
    // delay();

    if (e == null) {
      return;
    }

    FileDialog jfc = getSaveDialog(e.lang());
    jfc.setVisible(true);

    String f = jfc.getFile();
    if (f == null) {
      return;
    }
    String d = jfc.getDirectory();
    if (d == null) {
      throw new RuntimeException("Could not save file");
    }
    if (!f.endsWith("." + e.lang().fileExtension())) {
      f = f + "." + e.lang().fileExtension();
    }
    File file = new File(d, f);
    files.put(e.id, file);
    titles.put(e.id, file.getName());
    doSave(file, e.getText(), e.id);
    e.title = file.getName();
  }

  public static void setDirty(Integer i, boolean b) {
    dirty.put(i, b);
    CodeEditor<?, ?, ?> wanted = keys.get(i);
    String title = (b ? "*" : "  ") + titles.get(i);
    for (int tab = 0; tab < editors.getTabCount(); tab++) {
      CodeEditor<?, ?, ?> ed = (CodeEditor<?, ?, ?>) editors.getComponentAt(tab);
      if (Objects.equals(wanted, ed)) {
        editors.setTitleAt(tab, title);
        editors.setTabComponentAt(tab, new ButtonTabComponent(editors, x -> GUI.deInc(x)));
      }
    }
  }

  public static Boolean getDirty(Integer i) {
    Boolean ret = dirty.get(i);
    if (ret == null) {
      throw new RuntimeException();
    }
    return ret;
  }

  public static void optionsHaveChanged() {
    for (CodeEditor<?, ?, ?> c : keys.values()) {
      c.optionsHaveChanged();
    }
    String prev = UIManager.getLookAndFeel().getClass().getName();
    String next = IdeOptions.theCurrentOptions.getString(IdeOption.LOOK_AND_FEEL);
    if (!prev.equals(next)) {
      try {
        UIManager.setLookAndFeel(next);
        SwingUtilities.updateComponentTreeUI(GUI.topFrame);
      } catch (Exception e) {
        JOptionPane.showMessageDialog(null, e);
      }
    }
  }

  private static final Map<Integer, Boolean> dirty = new THashMap<>();
  public static final Map<Integer, CodeEditor<?, ?, ?>> keys = new THashMap<>();
  private static final Map<Integer, File> files = new THashMap<>();
  private static final Map<Integer, String> titles = new THashMap<>();
  private static int untitled_count = 0;

  public static Integer newAction(String title, String content, Language lang) {
    untitled_count++;
    if (title == null) {
      title = "Untitled " + untitled_count + "." + lang.fileExtension();
    }
    if (lang.equals(Language.EASIK) || lang.equals(Language.SKETCH)) {
      easik.Easik.main(new String[0], getEasik());
      return untitled_count;
    }
    CodeEditor<?, ?, ?> c = lang.createEditor(title, untitled_count, content);
    // c.startOutlineThread();
    int i = editors.getTabCount();
    keys.put(untitled_count, c);
    setDirty(untitled_count, false);

    titles.put(c.id, title);
    editors.addTab("  " + title, c);
    editors.setTabComponentAt(i, new ButtonTabComponent(editors, x -> GUI.deInc(x)));
    editors.setSelectedIndex(i);

    c.topArea.setCaretPosition(0);
    c.topArea.requestFocusInWindow();

    return c.id;
  }

  private static void delay() {}

  private static void formatActionCql() {
    CodeEditor<?, ?, ?> c = getSelectedEditor();
    if (c == null || !c.lang().equals(Language.CQL)) {
      return;
    }
    CqlCodeEditor cc = (CqlCodeEditor) c;
    cc.format();
  }
}
