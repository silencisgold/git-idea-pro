package icu.silencis.git;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.ide.util.PropertiesComponent;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class GitUi {
 private static final Set<Path> BUSY=ConcurrentHashMap.newKeySet();
 record Context(Project project,Path dir,String git,List<Path> selected){}
 record Choices(List<String> branches,List<String> commits,List<String> tags,List<String> stashes,List<String> files){}
 interface Work {GitEngine.Result execute(GitEngine.Job job,Consumer<String> out)throws Exception;}
 private static abstract class Dialog extends DialogWrapper {
  final JComponent panel;
  Dialog(Project p,String title,JComponent content){super(p);panel=content;setTitle(title);setResizable(true);init();}
  @Override protected JComponent createCenterPanel(){return panel;}
  public void cancelText(String text){setCancelButtonText(text);}
 }
 private static JPanel rows(){return new JPanel(new GridLayout(0,1,6,8));}
 private static JPanel row(String label,JComponent component){JPanel p=new JPanel(new BorderLayout(12,0));p.add(new JLabel(label),BorderLayout.WEST);p.add(component);return p;}
 private static String error(Throwable ex){while(ex.getCause()!=null)ex=ex.getCause();return ex.getMessage()==null?ex.toString():ex.getMessage();}
 private static JComboBox<String> combo(List<String> values,boolean editable){JComboBox<String> box=new JComboBox<>(values.toArray(String[]::new));box.setEditable(editable);box.setPrototypeDisplayValue("请选择或输入参数                                      ");return box;}
 private static String value(JComponent c){if(c instanceof JComboBox<?> b){Object v=b.isEditable()?b.getEditor().getItem():b.getSelectedItem();return v==null?"":v.toString();}return ((JTextField)c).getText();}
 private static GitEngine.Result query(Context c,List<String> args)throws Exception{return new GitEngine.Job().run(c.git,c.dir,args,Map.of(),s->{},30);}
 private static List<String> options(Context c,String... args){try{var r=query(c,List.of(args));return r.exit()==0?GitEngine.lines(r.output()):List.of();}catch(Exception e){return List.of();}}
 public static void open(AnActionEvent e,GitEngine.Command command){
  Project project=e.getProject();if(project==null)return;
  var virtual=e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY);List<Path> selected=new ArrayList<>();if(virtual!=null)for(var f:virtual)selected.add(Path.of(f.getPath()));
  Path initial=GitEngine.root(selected.isEmpty()?Path.of(Objects.requireNonNullElse(project.getBasePath(),System.getProperty("user.dir"))):selected.get(0));
  Path dir;try{dir=initial.toRealPath();if(!Files.isDirectory(dir))throw new Exception("项目目录不存在");}catch(Exception ex){Messages.showErrorDialog(project,error(ex),"工作目录无效");return;}
  String git=PropertiesComponent.getInstance().getValue("silencis.git.executable","git");
  if(git.isBlank())git="git";
  Context ctx=new Context(project,dir,git,selected);
  // Loading refs is cancellable and never blocks the event dispatch thread.
  JProgressBar progress=new JProgressBar();progress.setIndeterminate(true);
  Dialog loading=new Dialog(project,"读取仓库信息…",progress){};
  loading.setOKActionEnabled(false);
  SwingWorker<Choices,Void> worker=new SwingWorker<>(){
   @Override protected Choices doInBackground()throws Exception{
    var version=query(ctx,List.of("--version"));if(version.exit()!=0)throw new Exception(version.output());
    if(!List.of("init","clone","config").contains(command.tokens().get(0))&&!command.tokens().get(0).startsWith("@")){
     var repo=query(ctx,List.of("rev-parse","--show-toplevel"));if(repo.exit()!=0)throw new Exception("所选目录不是 Git 仓库");
    }
    return new Choices(options(ctx,"for-each-ref","--format=%(refname:short)","refs/heads","refs/remotes"),options(ctx,"log","-100","--format=%h %s"),options(ctx,"tag","--list"),options(ctx,"stash","list","--format=%gd: %s"),options(ctx,"ls-files"));
   }
   @Override protected void done(){loading.close(DialogWrapper.OK_EXIT_CODE);if(project.isDisposed())return;try{if(!isCancelled())form(ctx,command,get());}catch(Exception ex){Messages.showErrorDialog(project,error(ex),"读取 Git 信息失败");}}
  };
  SwingUtilities.invokeLater(worker::execute);loading.show();if(!worker.isDone())worker.cancel(true);
 }
 private static JComponent browse(JTextField field,boolean dirs){JPanel p=new JPanel(new BorderLayout(4,0));p.add(field);JButton b=new JButton("选择…");p.add(b,BorderLayout.EAST);b.addActionListener(ev->{JFileChooser ch=new JFileChooser();ch.setFileSelectionMode(dirs?JFileChooser.DIRECTORIES_ONLY:JFileChooser.FILES_ONLY);if(Files.exists(Path.of(field.getText())))ch.setSelectedFile(Path.of(field.getText()).toFile());if(ch.showOpenDialog(p)==JFileChooser.APPROVE_OPTION)field.setText(ch.getSelectedFile().getAbsolutePath());});return p;}
 private static void form(Context c,GitEngine.Command command,Choices choices){
  String op=command.tokens().get(0);
  if(op.equals("@rebase")){rebase(c,choices);return;}
  if(op.equals("@clean")){clean(c);return;}
  if(op.equals("@skip")||op.equals("@assume")){flagged(c,op);return;}
  if(op.startsWith("@")){filter(c,op.substring(1));return;}
  if(command.fields().isEmpty()){
   List<String> args=command.resolve(Map.of(),List.of());
   if(confirm(c,command.label(),args))execute(c,command.label(),(job,out)->op.equals("rebase")?GitRebase.resume(c.git,c.dir,args,job,out):job.run(c.git,c.dir,args,Map.of(),out,600));
   return;
  }
  JPanel panel=rows();panel.add(new JLabel("仓库："+c.dir));
  if(op.equals("update-index"))panel.add(new JLabel("标记只在本地生效，不取消跟踪，也不保证拉取或切换时保留修改。"));
  Map<String,JComponent> fields=new LinkedHashMap<>();List<String> selectedFiles=new ArrayList<>();
  for(String key:command.fields()){
   JComponent input;
   boolean newBranch=op.equals("branch")&&command.tokens().size()==2||command.tokens().contains("-b")||command.tokens().contains("-c");
   boolean newTag=op.equals("tag")&&!command.tokens().contains("-d");
   if(key.startsWith("分支")&&!newBranch)input=combo(choices.branches,true);
   else if(key.startsWith("提交")&&!key.equals("提交说明"))input=combo(choices.commits.stream().map(s->s.split(" ",2)[0]).toList(),true);
   else if(key.equals("标签")&&!newTag)input=combo(choices.tags,true);
   else if(key.equals("暂存引用"))input=combo(choices.stashes.stream().map(s->s.split(":",2)[0]).toList(),true);
   else if(key.equals("文件"))input=combo(choices.files,true);
   else input=new JTextField(40);
   fields.put(key,input);
   if(key.equals("文件")){
    for(Path path:c.selected)if(path.normalize().startsWith(c.dir.normalize()))selectedFiles.add(c.dir.relativize(path).toString());
    if(!selectedFiles.isEmpty())((JComboBox<?>)input).getEditor().setItem(selectedFiles.get(0));
    // Single-file commands do not silently become multi-file commands (blame/log).
    boolean multi=List.of("add","restore","rm","update-index").contains(op);
    if(!multi&&selectedFiles.size()>1)selectedFiles.subList(1,selectedFiles.size()).clear();
    JComponent field=input;JPanel filePanel=new JPanel(new BorderLayout(4,0));filePanel.add(field);JButton pick=new JButton(multi?"多选文件…":"选择文件…");filePanel.add(pick,BorderLayout.EAST);
    JLabel count=new JLabel(selectedFiles.size()>1?"已选择 "+selectedFiles.size()+" 个文件":"");
    pick.addActionListener(ev->{JFileChooser ch=new JFileChooser(c.dir.toFile());ch.setMultiSelectionEnabled(multi);ch.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);if(ch.showOpenDialog(panel)==JFileChooser.APPROVE_OPTION){selectedFiles.clear();var fs=multi?ch.getSelectedFiles():new java.io.File[]{ch.getSelectedFile()};for(var f:fs){Path path=f.toPath().toAbsolutePath().normalize();if(!path.startsWith(c.dir)){Messages.showErrorDialog("文件必须位于所选仓库内","文件选择");selectedFiles.clear();return;}selectedFiles.add(c.dir.relativize(path).toString());}if(!selectedFiles.isEmpty())((JComboBox<?>)field).getEditor().setItem(selectedFiles.get(0));count.setText("已选择 "+selectedFiles.size()+" 个文件");}});
    panel.add(row(key,filePanel));panel.add(count);
   }else if(key.contains("目录")||key.equals("输出文件"))panel.add(row(key,browse((JTextField)input,key.contains("目录"))));
   else panel.add(row(key,input));
  }
  if(!choices.commits.isEmpty()&&command.fields().stream().anyMatch(k->k.startsWith("提交")&&!k.equals("提交说明"))){JTextArea refs=new JTextArea(String.join("\n",choices.commits),6,64);refs.setEditable(false);panel.add(new JScrollPane(refs));}
  Dialog dialog=new Dialog(c.project,command.label(),panel){
   @Override protected void doOKAction(){try{
    Map<String,String> values=new HashMap<>();fields.forEach((k,v)->values.put(k,value(v)));
    List<String> files=selectedFiles;
    if(fields.containsKey("文件")&&!selectedFiles.isEmpty()&&!value(fields.get("文件")).equals(selectedFiles.get(0)))files=List.of();
    List<String> args=command.resolve(values,files);
    if(!confirm(c,command.label(),args))return;
    super.doOKAction();execute(c,command.label(),(job,out)->args.get(0).equals("rebase")?GitRebase.resume(c.git,c.dir,args,job,out):job.run(c.git,c.dir,args,Map.of(),out,600));
   }catch(Exception ex){setErrorText(error(ex));}}
  };dialog.show();
 }
 private static boolean confirm(Context c,String label,List<String> args){
  String op=args.get(0);
  boolean read=List.of("status","diff","log","show","blame","reflog","ls-files","fsck").contains(op)||(op.equals("config")&&args.contains("--list"))||(op.equals("branch")&&(args.size()==1||args.contains("-a")||args.contains("-v")))||(op.equals("tag")&&args.size()==1)||(op.equals("stash")&&args.contains("list"))||(op.equals("remote")&&args.contains("-v"))||(op.equals("clean")&&args.contains("-nd"));
  if(read)return true;
  String warning="确认执行“"+label+"”？\n仓库："+c.dir;
  if(op.equals("reset")&&args.contains("--hard")||op.equals("clean")||op.equals("restore")&&!args.contains("--staged"))warning+="\n此操作可能永久丢弃本地文件或修改。";
  if(args.contains("--force")||args.contains("--force-with-lease"))warning+="\n此操作将改写远程历史，可能影响其他协作者。";
  if(op.equals("stash")&&(args.contains("clear")||args.contains("drop")))warning+="\n删除的暂存记录无法通过本插件恢复。";
  return Messages.showYesNoDialog(c.project,warning,"确认操作",Messages.getWarningIcon())==Messages.YES;
 }
 private static void execute(Context c,String title,Work work){
  if(!BUSY.add(c.dir)){Messages.showErrorDialog(c.project,"此仓库已有操作正在运行，请等待完成或取消。","Git");return;}
  JTextArea output=new JTextArea(26,95);output.setEditable(false);
  // Logical fonts retain platform fallback for Chinese glyphs in IDE themes.
  output.setFont(new Font(Font.MONOSPACED,Font.PLAIN,output.getFont().getSize()));
  JLabel state=new JLabel("正在执行…（最长 10 分钟）");JPanel panel=new JPanel(new BorderLayout(6,6));panel.add(state,BorderLayout.NORTH);panel.add(new JScrollPane(output));
  JButton save=new JButton("保存结果…");panel.add(save,BorderLayout.SOUTH);save.addActionListener(ev->{JFileChooser ch=new JFileChooser();if(ch.showSaveDialog(panel)==JFileChooser.APPROVE_OPTION)try{Files.writeString(ch.getSelectedFile().toPath(),output.getText(),StandardCharsets.UTF_8);}catch(Exception ex){Messages.showErrorDialog(error(ex),"保存失败");}});
  GitEngine.Job job=new GitEngine.Job();final boolean[] finished={false};
  Dialog dialog=new Dialog(c.project,title,panel){@Override public void doCancelAction(){if(!finished[0]){job.cancel();state.setText("正在停止；已完成的修改不会自动撤销…");}else super.doCancelAction();}};
  dialog.setOKActionEnabled(false);dialog.cancelText("取消执行");
  SwingWorker<GitEngine.Result,String> worker=new SwingWorker<>(){
   @Override protected GitEngine.Result doInBackground()throws Exception{return work.execute(job,this::publish);}
   @Override protected void process(List<String> chunks){for(String chunk:chunks){output.append(chunk);if(output.getDocument().getLength()>500_000)output.replaceRange("",0,output.getDocument().getLength()-400_000);}output.setCaretPosition(output.getDocument().getLength());}
   @Override protected void done(){BUSY.remove(c.dir);finished[0]=true;dialog.cancelText("关闭");try{var r=get();state.setText(r.exit()==0?"执行成功":"执行失败，退出码："+r.exit());}catch(Exception ex){state.setText("执行停止或失败");output.append("\n"+error(ex));}LocalFileSystem.getInstance().refreshIoFiles(List.of(c.dir.toFile()),true,true,null);}
  };
  SwingUtilities.invokeLater(worker::execute);dialog.show();
 }
 private static void filtered(Context c,String title,String mode,String argument,List<String> source){execute(c,title,(job,out)->{var r=job.run(c.git,c.dir,source,Map.of(),s->{},60);String text=r.exit()==0?GitEngine.filter(r.output(),mode,argument):r.output();out.accept(text);return new GitEngine.Result(r.exit(),text);});}
 private static void filter(Context c,String mode){
  JPanel panel=rows();JComboBox<String> source=combo(List.of("提交历史","文件标记","状态","操作记录"),false);JTextField argument=new JTextField(mode.equals("first")||mode.equals("last")?"10":"",40);panel.add(row("数据来源",source));if(!mode.equals("count"))panel.add(row(mode.equals("first")||mode.equals("last")?"行数":"包含文本",argument));
  Dialog d=new Dialog(c.project,"筛选 Git 输出",panel){@Override protected void doOKAction(){try{if(mode.equals("first")||mode.equals("last")){int n=Integer.parseInt(argument.getText());if(n<0)throw new Exception("行数不能为负数");}super.doOKAction();List<String> args=switch(source.getSelectedIndex()){case 1->List.of("ls-files","-v");case 2->List.of("status","-s");case 3->List.of("reflog");default->List.of("log","--oneline");};filtered(c,"筛选结果",mode,argument.getText(),args);}catch(Exception ex){setErrorText(error(ex));}}};d.show();
 }
 private static void flagged(Context c,String op){
  execute(c,op.equals("@skip")?"跳过工作区检查的文件":"假设不变的文件",(job,out)->{var r=job.run(c.git,c.dir,List.of("ls-files","-v"),Map.of(),s->{},60);String text=r.exit()==0?GitEngine.filter(r.output(),op.equals("@skip")?"skip":"assume",""):r.output();out.accept(text.isEmpty()?"没有匹配的文件":text);return new GitEngine.Result(r.exit(),text);});
 }
 private static void clean(Context c){
  prepare(c,"读取未跟踪文件",List.of("ls-files","--others","--exclude-standard","-z"),result->{
   if(result.exit()!=0){Messages.showErrorDialog(c.project,result.output(),"读取失败");return;}
   String[] files=result.output().split("\0");if(result.output().isEmpty()){Messages.showInfoMessage(c.project,"没有未跟踪文件","清理");return;}
   JList<String> list=new JList<>(files);list.setVisibleRowCount(16);list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);JPanel panel=new JPanel(new BorderLayout());panel.add(new JLabel("选择要删除的未跟踪文件（可多选，不包含忽略文件）"),BorderLayout.NORTH);panel.add(new JScrollPane(list));
   Dialog d=new Dialog(c.project,"交互式清理",panel){@Override protected void doOKAction(){if(list.isSelectionEmpty()){setErrorText("请选择文件");return;}List<String> args=new ArrayList<>(List.of("clean","-f","--"));args.addAll(list.getSelectedValuesList());if(!confirm(c,"删除所选未跟踪文件",args))return;super.doOKAction();execute(c,"清理所选文件",(job,out)->job.run(c.git,c.dir,args,Map.of(),out,600));}};d.show();
  });
 }
 private static void prepare(Context c,String title,List<String> args,Consumer<GitEngine.Result> next){
  JProgressBar progress=new JProgressBar();progress.setIndeterminate(true);Dialog dialog=new Dialog(c.project,title,progress){};dialog.setOKActionEnabled(false);GitEngine.Job job=new GitEngine.Job();
  SwingWorker<GitEngine.Result,Void> worker=new SwingWorker<>(){@Override protected GitEngine.Result doInBackground()throws Exception{return job.run(c.git,c.dir,args,Map.of(),s->{},30);}@Override protected void done(){boolean cancelled=!dialog.isVisible();dialog.close(DialogWrapper.OK_EXIT_CODE);if(cancelled||c.project.isDisposed())return;try{next.accept(get());}catch(Exception ex){Messages.showErrorDialog(c.project,error(ex),title);}}};SwingUtilities.invokeLater(worker::execute);dialog.show();if(!worker.isDone())job.cancel();
 }
 private static String shellQuote(String text){return "'"+text.replace('\\','/').replace("'","'\\''")+"'";}
 private static void rebase(Context c,Choices choices){
  JPanel setup=rows();JComboBox<String> upstream=combo(List.of("HEAD~3","HEAD~2","HEAD~1"),true);setup.add(row("基准提交（不含）",upstream));setup.add(new JLabel("将在下一步按从旧到新的顺序编排提交；含合并提交的范围请使用 IDE 内置变基。"));
  Dialog first=new Dialog(c.project,"选择变基范围",setup){};if(!first.showAndGet())return;String base=value(upstream);if(base.isBlank()||base.startsWith("-")){Messages.showErrorDialog("基准无效","变基");return;}
  prepare(c,"读取变基提交",List.of("log","--reverse","--format=%H %s",base+"..HEAD"),r->{
   if(r.exit()!=0){Messages.showErrorDialog(r.output(),"读取失败");return;}
   List<String> commits=GitEngine.lines(r.output());if(commits.isEmpty()){Messages.showInfoMessage("范围内没有提交","变基");return;}
   DefaultTableModel model=new DefaultTableModel(new String[]{"操作","提交","说明"},0){@Override public boolean isCellEditable(int row,int col){return col==0||col==2;}};
   for(String line:commits){String[] p=line.split(" ",2);model.addRow(new Object[]{"保留",p[0],p.length>1?p[1]:""});}
   JTable table=new JTable(model);table.getColumnModel().getColumn(0).setCellEditor(new DefaultCellEditor(combo(List.of("保留","合并到前一个","合并并丢弃说明","修改说明","删除","暂停编辑"),false)));table.setRowHeight(26);
   JPanel panel=new JPanel(new BorderLayout(5,5));panel.add(new JScrollPane(table));JPanel buttons=new JPanel();JButton up=new JButton("上移"),down=new JButton("下移");buttons.add(up);buttons.add(down);panel.add(buttons,BorderLayout.SOUTH);panel.add(new JLabel("从上到下执行；合并保留提交说明。冲突后解决文件，再从菜单继续或取消变基。"),BorderLayout.NORTH);
   up.addActionListener(ev->{if(table.isEditing())table.getCellEditor().stopCellEditing();int i=table.getSelectedRow();if(i>0){model.moveRow(i,i,i-1);table.setRowSelectionInterval(i-1,i-1);}});down.addActionListener(ev->{if(table.isEditing())table.getCellEditor().stopCellEditing();int i=table.getSelectedRow();if(i>=0&&i<model.getRowCount()-1){model.moveRow(i,i,i+1);table.setRowSelectionInterval(i+1,i+1);}});
   Dialog dialog=new Dialog(c.project,"图形化交互式变基",panel){@Override protected void doOKAction(){if(table.isEditing())table.getCellEditor().stopCellEditing();StringBuilder todo=new StringBuilder();Properties newMessages=new Properties();boolean seen=false;
    for(int i=0;i<model.getRowCount();i++){String action=switch(model.getValueAt(i,0).toString()){case "合并到前一个"->"squash";case "合并并丢弃说明"->"fixup";case "修改说明"->"reword";case "删除"->"drop";case "暂停编辑"->"edit";default->"pick";};if((action.equals("squash")||action.equals("fixup"))&&!seen){setErrorText("首个保留提交不能合并到前一个");return;}if(action.equals("reword")){String text=model.getValueAt(i,2).toString();if(text.isBlank()){setErrorText("提交说明不能为空");return;}newMessages.setProperty(model.getValueAt(i,1).toString(),text);}if(!action.equals("drop"))seen=true;todo.append(action).append(' ').append(model.getValueAt(i,1)).append('\n');}
    if(!confirm(c,"按编排改写本地提交历史",List.of("rebase")))return;super.doOKAction();execute(c,"交互式变基",(job,out)->GitRebase.start(c.git,c.dir,base,todo.toString(),newMessages,job,out));
   }};dialog.show();
  });
 }
}



