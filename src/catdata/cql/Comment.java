package catdata.cql;

import java.util.Objects;

public class Comment implements Semantics {

  @Override
  public int size() {
    return 0;
  }

  public final String comment;
  public final boolean isMarkdown;

  public Comment(String comment, boolean isMarkdown) {
    this.comment = comment;
    this.isMarkdown = isMarkdown;
  }

  @Override
  public int hashCode() {
    return Objects.hash(comment, isMarkdown);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (Comment) obj;
    if (!Objects.equals(comment, other.comment)) {
      return false;
    }
    if (isMarkdown != other.isMarkdown) return false;
    return true;
  }

  @Override
  public String toString() {
    return comment.trim();
  }

  @Override
  public Kind kind() {
    return Kind.COMMENT;
  }
}
