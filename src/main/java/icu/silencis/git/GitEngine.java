package icu.silencis.git;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.regex.*;

/** Shell-free Git execution shared by the IDE UI and integration tests. */
public final class GitEngine {
 public record Command(String category,String label,List<String> tokens) {
  public Set<String> fields() {
   Set<String> result=new LinkedHashSet<>();
   for(String token:tokens) {var m=Pattern.compile("\\{([^{}]+)}").matcher(token);while(m.find())result.add(m.group(1));}
   return result;
  }
  public List<String> resolve(Map<String,String> values,List<String> files) {
   List<String> result=new ArrayList<>();
   for(String token:tokens) {
    if(token.equals("{文件}") && !files.isEmpty()) {result.addAll(files);continue;}
    var m=Pattern.compile("\\{([^{}]+)}").matcher(token);StringBuffer out=new StringBuffer();
    while(m.find()) {
     String value=values.get(m.group(1));
     if(value==null||value.isBlank())throw new IllegalArgumentException("请填写："+m.group(1));
     if(value.indexOf('\0')>=0||value.indexOf('\n')>=0||value.indexOf('\r')>=0)throw new IllegalArgumentException("字段不能含换行或空字符");
     if(value.startsWith("-") && !m.group(1).equals("提交说明") && !m.group(1).equals("说明"))throw new IllegalArgumentException("参数不能以 - 开头："+m.group(1));
     m.appendReplacement(out,Matcher.quoteReplacement(value));
    }
    m.appendTail(out);result.add(out.toString());
   }
   return result;
  }
 }
 public record Result(int exit,String output) {}
 public static List<Command> catalog(InputStream input)throws IOException {
  if(input==null)throw new IOException("缺少命令目录");
  List<Command> result=new ArrayList<>();
  for(String line:new String(input.readAllBytes(),StandardCharsets.UTF_8).replace("\uFEFF","").split("\\R")) {
   if(line.isBlank()||line.startsWith("#"))continue;
   String[] p=line.split("\t",-1);
   if(p.length!=3)throw new IOException("命令目录格式错误："+line);
   result.add(new Command(p[0],p[1],List.of(p[2].split("\\|",-1))));
  }
  return List.copyOf(result);
 }
 public static Path root(Path start) {
  Path p=Files.isDirectory(start)?start:start.getParent();
  for(Path q=p;q!=null;q=q.getParent())if(Files.exists(q.resolve(".git")))return q;
  return p;
 }
 public static final class Job {
  private volatile Process process;
  private volatile boolean cancelled;
  public void cancel() {cancelled=true;Process p=process;if(p!=null){p.descendants().forEach(ProcessHandle::destroyForcibly);p.destroyForcibly();}}
  public Result run(String git,Path dir,List<String> arguments,Map<String,String> env,Consumer<String> output,long timeoutSeconds)throws Exception {
   if(cancelled)throw new CancellationException("操作已取消");
   List<String> argv=new ArrayList<>(List.of(git,"--no-pager","-c","color.ui=false","-c","core.quotepath=false","-c","i18n.logOutputEncoding=UTF-8"));argv.addAll(arguments);
   ProcessBuilder builder=new ProcessBuilder(argv).directory(dir.toFile()).redirectErrorStream(true);
   builder.environment().put("GIT_TERMINAL_PROMPT","0");builder.environment().put("GCM_INTERACTIVE","never");
   builder.environment().put("GIT_PAGER","cat");builder.environment().put("GIT_EDITOR",":");builder.environment().put("GIT_SEQUENCE_EDITOR",":");
   builder.environment().putAll(env);
   process=builder.start();process.getOutputStream().close();if(cancelled)cancel();
   ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"git-tools-timeout");t.setDaemon(true);return t;});
   var timeout=timer.schedule(this::cancel,timeoutSeconds,TimeUnit.SECONDS);
   StringBuilder captured=new StringBuilder();
   try(var reader=new InputStreamReader(process.getInputStream(),StandardCharsets.UTF_8)) {
    char[] buffer=new char[4096];int n;
    while((n=reader.read(buffer))!=-1) {String chunk=new String(buffer,0,n);if(captured.length()<2_000_000)captured.append(chunk,0,Math.min(chunk.length(),2_000_000-captured.length()));output.accept(chunk);}
    int exit=process.waitFor();if(cancelled)throw new CancellationException("已取消或超过执行时限；已完成的 Git 修改不会自动撤销");
    return new Result(exit,captured.toString());
   } finally {timeout.cancel(false);timer.shutdownNow();if(process.isAlive())cancel();}
  }
 }
 public static List<String> lines(String text) {return text.lines().filter(s->!s.isBlank()).toList();}
 public static String filter(String text,String mode,String value) {
  List<String> rows=text.lines().toList();
  return switch(mode) {
   case "skip" -> String.join("\n",rows.stream().filter(s->s.startsWith("S ")).toList());
   case "assume" -> String.join("\n",rows.stream().filter(s->s.startsWith("h ")).toList());
   case "first" -> String.join("\n",rows.stream().limit(Integer.parseInt(value)).toList());
   case "last" -> String.join("\n",rows.subList(Math.max(0,rows.size()-Integer.parseInt(value)),rows.size()));
   case "count" -> String.valueOf(rows.size());
   case "contains" -> String.join("\n",rows.stream().filter(s->s.contains(value)).toList());
   case "containsIgnoreCase" -> String.join("\n",rows.stream().filter(s->s.toLowerCase(Locale.ROOT).contains(value.toLowerCase(Locale.ROOT))).toList());
   default -> text;
  };
 }
}
