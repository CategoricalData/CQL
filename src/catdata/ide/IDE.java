package catdata.ide;

import catdata.DeadLockDetector;
import catdata.Pair;
import catdata.cql.exp.CqlParserFactory;
import catdata.ide.IdeOptions.IdeOption;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.HeadlessException;
import java.awt.MenuBar;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.CommandLineParser;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.HelpFormatter;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;

/** GUI entry point. */
public class IDE {

  public static void main(String... args) {
    final Options options = new Options();

    options.addOption(
        Option.builder("i").longOpt("input").required(false).desc("input file").hasArgs().build());

    final CommandLineParser cmdlineParser = new DefaultParser();
    final HelpFormatter formatter = new HelpFormatter();

    CommandLine tempCmdLine = null;
    try {
      tempCmdLine = cmdlineParser.parse(options, args);
    } catch (ParseException e) {
      System.out.println(e.getMessage());
      formatter.printHelp("utility-name", options);
      System.exit(1);
      return;
    }
    final CommandLine cmdLine = tempCmdLine;

    String aqlParser = "combinator"; // cmdLine.getOptionValue("aqlparser","combinator");
    switch (aqlParser.toLowerCase()) {
      case "combinator":
        // System.out.println("combinator parser used");
        CqlParserFactory.mode = CqlParserFactory.Mode.COMBINATOR;
        break;
      case "antlr4":
        // System.out.println("antlr4 parser used");
        CqlParserFactory.mode = CqlParserFactory.Mode.ANTLR4;
        break;
      default:
        // System.out.println("default combinator parser used");
        CqlParserFactory.mode = CqlParserFactory.Mode.COMBINATOR;
        break;
    }

    System.setProperty("apple.eawt.quitStrategy", "CLOSE_ALL_WINDOWS");
    // apple.awt.application.name
    Toolkit.getDefaultToolkit().setDynamicLayout(true);

    SwingUtilities.invokeLater(
        () -> {
          try {
            DefunctGlobalOptions.load();
          } catch (Exception ex) {
            ex.printStackTrace();
          }

          try {
            try {
              UIManager.setLookAndFeel(
                  IdeOptions.theCurrentOptions.getString(IdeOption.LOOK_AND_FEEL));
            } catch (Exception ex) {
              ex.printStackTrace();
            }
            JFrame f = new JFrame("CQL IDE");

            Pair<JPanel, MenuBar> gui = GUI.makeGUI(f);

            f.setContentPane(gui.first);
            f.setMenuBar(gui.second);
            f.pack();
            f.setSize(1024, 640);
            f.setLocationRelativeTo(null);
            f.setVisible(true);

            f.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            f.addWindowListener(
                new WindowAdapter() {
                  @Override
                  public void windowClosing(WindowEvent windowEvent) {
                    GUI.exitAction();
                  }
                });

            String[] inputFilePath = cmdLine.getOptionValues("input");
            if (inputFilePath == null) {
              GUI.newAction(null, "", Language.getDefault());
            } else if (inputFilePath.length == 0) {
              GUI.newAction(null, "", Language.getDefault());
            } else {
              File[] fs = new File[inputFilePath.length];
              int i = 0;
              for (String s : inputFilePath) {
                fs[i++] = new File(s);
              }
              GUI.openAction(fs);
            }

            ((CodeEditor<?, ?, ?>) GUI.editors.getComponentAt(0)).topArea.requestFocusInWindow();

            // Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler());

            DeadLockDetector.makeDeadLockDetector();

          } catch (HeadlessException e) {
            e.printStackTrace();
            //        JOptionPane.showMessageDialog(null, "Unrecoverable error, restart IDE: " +
            // e.getMessage());
          }
        });
    /*
    new Thread(() -> {
    	try {
    		URL u = new URL("https://www.categoricaldata.net/version.php");
    		URLConnection c = u.openConnection();
    		c.connect();
    		String l = Util.readFile(new InputStreamReader(c.getInputStream()));
    		long newest = Long.parseLong(l.trim());

    		File jf = new File("cql.jar");

    		/*
    		if (jf.exists()) {
    			long current = jf.lastModified();
    			// System.out.println("cql.jar file modification date: " + new
    			// Date(current).toLocaleString());

    			System.out.println("Newest cql.jar version: " + new Date(newest).toLocaleString());
    			System.out.println("Current cql.jar version: " + new Date(current).toLocaleString());
    			if (newest > current) {
    				int x = JOptionPane.showConfirmDialog(null,
    						"New Version Available (based on local cql.jar timestamp) - Download and Exit?",
    						"Update?", JOptionPane.YES_NO_OPTION);
    				if (JOptionPane.YES_OPTION == x) {
    					Desktop.getDesktop().browse(new URI("http://categoricaldata.net/download"));
    					System.exit(0);
    				}
    			}
    		}
    	} catch (Exception ex) {
    		ex.printStackTrace();
    	}

    }).start(); */
  }

  {
    try {
      new FlatLightLaf();
    } catch (Throwable ex) {
      System.err.println("Failed to initialize LaF");
    }
  }

  static {
    System.setProperty("polyglot.engine.WarnInterpreterOnly", "false");
  }
}
