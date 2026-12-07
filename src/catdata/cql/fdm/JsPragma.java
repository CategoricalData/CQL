package catdata.cql.fdm;

import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.ExternalCodeUtils;
import catdata.cql.Pragma;
import catdata.cql.exp.CqlEnv;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

public class JsPragma extends Pragma {

  private final List<String> jss;

  private final List<String> responses = new LinkedList<>();

  private final CqlEnv env;

  private final CqlOptions options;

  public JsPragma(List<String> jss, Map<String, String> o, CqlEnv env) {
    this.jss = jss;
    this.env = env;
    this.options = new CqlOptions(o, env.defaults);
  }

  @Override
  public void execute() {
    List<String> ret = new LinkedList<>();
    String e = (String) options.getOrDefault(CqlOption.js_env_name);
    try (ExternalCodeUtils ext = new ExternalCodeUtils()) {
      ext.bind(ExternalCodeUtils.LANG_JS, e, env);
      for (String js : jss) {
        try {
          Object o = ext.eval(ExternalCodeUtils.LANG_JS, Object.class, js);
          ret.add(js + (o == null ? "" : " : " + o));
        } catch (Exception ex) {
          ex.printStackTrace();
          ret.add(js + " : " + ex.getMessage());
        }
      }
    }
    responses.add(Util.sep(ret, "\n"));
  }

  @Override
  public String toString() {
    return Util.sep(responses, "\n\n--------------\n\n");
  }
}
