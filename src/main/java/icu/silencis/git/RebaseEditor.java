package icu.silencis.git;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Runs in a separate JBR process as Git's editor; requires no IDE classes. */
public final class RebaseEditor {
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("Expected git directory, messages file, edit file");
  Path done=Path.of(args[0],"rebase-merge","done");if(!Files.exists(done))return;
  List<String> lines=Files.readAllLines(done,StandardCharsets.UTF_8).stream().filter(s->!s.isBlank()&&!s.startsWith("#")).toList();if(lines.isEmpty())return;
  String[] last=lines.get(lines.size()-1).split("\\s+",3);if(last.length<2||!last[0].equals("reword"))return;
  Properties messages=new Properties();try(var reader=Files.newBufferedReader(Path.of(args[1]),StandardCharsets.UTF_8)){messages.load(reader);}
  String text=messages.getProperty(last[1]);if(text==null){for(String key:messages.stringPropertyNames())if(key.startsWith(last[1])){text=messages.getProperty(key);break;}}
  if(text==null||text.isBlank())throw new IllegalArgumentException("Missing reword message");
  Files.writeString(Path.of(args[2]),text+"\n",StandardCharsets.UTF_8);
 }
}
