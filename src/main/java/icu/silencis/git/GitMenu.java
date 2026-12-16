package icu.silencis.git;
import com.intellij.openapi.actionSystem.*;
import java.util.*;

public final class GitMenu extends ActionGroup {
 private static final List<GitEngine.Command> COMMANDS=load();
 static List<GitEngine.Command> load(){try(var in=GitMenu.class.getResourceAsStream("/commands.tsv")){return GitEngine.catalog(in);}catch(Exception e){throw new IllegalStateException(e);}}
 public GitMenu(){super("Git 图形操作",true);}
 @Override public AnAction[] getChildren(AnActionEvent event){
  Map<String,DefaultActionGroup> groups=new LinkedHashMap<>();
  for(var command:COMMANDS)groups.computeIfAbsent(command.category(),s->new DefaultActionGroup(s,true)).add(new AnAction(command.label()){
   @Override public void update(AnActionEvent e){e.getPresentation().setEnabled(e.getProject()!=null);}
   @Override public void actionPerformed(AnActionEvent e){GitUi.open(e,command);}
  });
  return groups.values().toArray(AnAction[]::new);
 }
}
