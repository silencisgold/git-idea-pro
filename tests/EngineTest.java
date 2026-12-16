package icu.silencis.git;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public final class EngineTest {
 private static int checks;
 private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 private static GitEngine.Result run(Path dir,String... args)throws Exception{return new GitEngine.Job().run("git",dir,List.of(args),Map.of("GIT_CONFIG_GLOBAL",dir.resolve("empty-global").toString(),"GIT_CONFIG_NOSYSTEM","1"),s->{},20);}
 private static String ok(Path dir,String... args)throws Exception{var r=run(dir,args);check(r.exit()==0,Arrays.toString(args)+"\n"+r.output());return r.output();}
 public static void main(String[] args)throws Exception{
  try(var in=EngineTest.class.getResourceAsStream("/commands.tsv")){
   var catalog=GitEngine.catalog(in);check(catalog.size()>100,"完整命令目录");
   Set<String> ids=new HashSet<>();
   for(var command:catalog){check(ids.add(command.category()+"/"+command.label()),"重复菜单："+command.label());Map<String,String> values=new HashMap<>();for(String key:command.fields())values.put(key,"测试 value");var resolved=command.resolve(values,List.of());check(!resolved.isEmpty(),"空命令");for(String token:resolved)check(!token.contains("{"),"占位符未替换："+token);}
   check(catalog.stream().anyMatch(c->c.tokens().contains("--skip-worktree")),"skip-worktree");
  }
  var command=new GitEngine.Command("","",List.of("commit","-m","{提交说明}"));
  check(command.resolve(Map.of("提交说明","$(echo test); \"中文\""),List.of()).get(2).equals("$(echo test); \"中文\""),"参数不得经过 shell");
  check(new GitEngine.Command("","",List.of("update-index","--skip-worktree","--","{文件}")).resolve(Map.of(),List.of("a b","中文.txt")).equals(List.of("update-index","--skip-worktree","--","a b","中文.txt")),"多文件参数");
  check(GitEngine.filter("S a\nh b\nH c\n","skip","").equals("S a"),"skip 筛选");
  check(GitEngine.filter("S a\nh b\nH c\n","assume","").equals("h b"),"assume 筛选");
  check(GitEngine.filter("a\nb\nc\n","first","2").equals("a\nb"),"前 N 行");
  check(GitEngine.filter("a\nb\nc\n","last","2").equals("b\nc"),"后 N 行");
  check(GitEngine.filter("a\nb\nc\n","count","").equals("3"),"行数");
  check(GitEngine.filter("Hello\nworld","containsIgnoreCase","HELLO").equals("Hello"),"不区分大小写");
  Path dir=Files.createTempDirectory("idea-git-integration-");
  try{
   ok(dir,"init");ok(dir,"config","user.name","Plugin Test");ok(dir,"config","user.email","test@example.invalid");
   Path file=dir.resolve("中文 file.txt");Files.writeString(file,"initial\n");Files.writeString(dir.resolve(".gitignore"),"*.ignored\n");
   ok(dir,"add",".");ok(dir,"commit","-m","initial");
   check(GitEngine.root(file).equals(dir),"仓库识别");
   ok(dir,"update-index","--skip-worktree","--",".gitignore");check(ok(dir,"ls-files","-v").contains("S .gitignore"),"设置 skip-worktree");
   ok(dir,"update-index","--no-skip-worktree","--",".gitignore");check(ok(dir,"ls-files","-v").contains("H .gitignore"),"取消 skip-worktree");
   ok(dir,"update-index","--assume-unchanged","--","中文 file.txt");check(ok(dir,"ls-files","-v").contains("h 中文 file.txt")||ok(dir,"ls-files","-v").contains("h \""),"设置 assume-unchanged");ok(dir,"update-index","--no-assume-unchanged","--","中文 file.txt");
   Files.writeString(file,"changed\n");ok(dir,"stash","-u");check(Files.readString(file).equals("initial\n"),"stash 保存");ok(dir,"stash","pop");check(Files.readString(file).equals("changed\n"),"stash 恢复");
   ok(dir,"restore","--","中文 file.txt");check(Files.readString(file).equals("initial\n"),"恢复文件");
   Files.writeString(dir.resolve("untracked.txt"),"remove");check(ok(dir,"clean","-nd").contains("untracked"),"清理预览");check(Files.exists(dir.resolve("untracked.txt")),"预览不得删除");ok(dir,"clean","-f","--","untracked.txt");check(!Files.exists(dir.resolve("untracked.txt")),"选择清理");
   ok(dir,"branch","feature");ok(dir,"switch","feature");ok(dir,"tag","v-test");check(ok(dir,"tag").contains("v-test"),"标签");
   ok(dir,"rm","--cached","--","中文 file.txt");check(Files.exists(file),"取消跟踪保留文件");ok(dir,"restore","--staged","--","中文 file.txt");
   Files.writeString(file,"second\n");ok(dir,"add",".");ok(dir,"commit","-m","second");ok(dir,"revert","--no-edit","HEAD");check(Files.readString(file).equals("initial\n"),"反向提交");
   Path zip=dir.resolve("export.zip");ok(dir,"archive","--format=zip","--output="+zip,"HEAD");check(Files.size(zip)>0,"归档");
   check(run(dir,"rev-parse","missing-ref").exit()!=0,"失败退出码");
   Files.writeString(file,"rebase one\n");ok(dir,"add","--","中文 file.txt");ok(dir,"commit","-m","rebase one");Files.writeString(file,"rebase two\n");ok(dir,"add","--","中文 file.txt");ok(dir,"commit","-m","rebase two");
   List<String> range=GitEngine.lines(ok(dir,"log","--reverse","--format=%H","HEAD~2..HEAD"));Properties rewrite=new Properties();rewrite.setProperty(range.get(0),"图形改写说明");
   var rebased=GitRebase.start("git",dir,"HEAD~2","reword "+range.get(0)+"\nsquash "+range.get(1)+"\n",rewrite,new GitEngine.Job(),s1->{});
   check(rebased.exit()==0,"真实交互式变基："+rebased.output());check(ok(dir,"log","-1","--format=%B").contains("图形改写说明"),"变基后的说明");check(!Files.exists(dir.resolve(".git/silencis-rebase-plan")),"变基计划清理");
   Files.writeString(file,"third\n");ok(dir,"add",".");ok(dir,"commit","-m","third");Files.writeString(file,"fourth\n");ok(dir,"add",".");ok(dir,"commit","-m","fourth");
   range=GitEngine.lines(ok(dir,"log","--reverse","--format=%H","HEAD~2..HEAD"));rewrite=new Properties();rewrite.setProperty(range.get(1),"暂停后改写说明");
   var paused=GitRebase.start("git",dir,"HEAD~2","edit "+range.get(0)+"\nreword "+range.get(1)+"\n",rewrite,new GitEngine.Job(),s1->{});check(paused.exit()==0,"暂停编辑："+paused.output());check(Files.exists(dir.resolve(".git/silencis-rebase-plan")),"暂停时保留计划");
   var resumed=GitRebase.resume("git",dir,List.of("rebase","--continue"),new GitEngine.Job(),s1->{});check(resumed.exit()==0,"继续变基："+resumed.output());check(ok(dir,"log","-1","--format=%B").contains("暂停后改写说明"),"继续后修改说明");
   Path gitDir=dir.resolve(".git");Path rebaseState=gitDir.resolve("rebase-merge");Files.createDirectories(rebaseState);
   Files.writeString(rebaseState.resolve("done"),"reword abc123\n");Path messages=dir.resolve("messages.properties");java.util.Properties props=new java.util.Properties();props.setProperty("abc123","修改后的说明\n第二行");try(var writer=Files.newBufferedWriter(messages)){props.store(writer,"");}
   Path edit=dir.resolve("COMMIT_EDITMSG");Files.writeString(edit,"old");
   Class.forName("icu.silencis.git.RebaseEditor").getMethod("main",String[].class).invoke(null,(Object)new String[]{gitDir.toString(),messages.toString(),edit.toString()});
   check(Files.readString(edit).equals("修改后的说明\n第二行\n"),"图形变基修改提交说明");Files.delete(rebaseState.resolve("done"));Files.delete(rebaseState);
   GitEngine.Job cancelled=new GitEngine.Job();cancelled.cancel();boolean cancelledOk=false;try{cancelled.run("git",dir,List.of("status"),Map.of(),s->{},5);}catch(CancellationException ex){cancelledOk=true;}check(cancelledOk,"取消操作");
  }finally{try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList()){p.toFile().setWritable(true);Files.deleteIfExists(p);}}}
  System.out.println("PASS: "+checks+" assertions; catalog, arguments, filters and real Git workflows");
 }
}



