package icu.silencis.git;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

public final class GitRebase {
 private static String quote(String s){return "'"+s.replace('\\','/').replace("'","'\\''")+"'";}
 private static Path gitDir(String git,Path dir)throws Exception{var r=new GitEngine.Job().run(git,dir,List.of("rev-parse","--absolute-git-dir"),Map.of(),s->{},30);if(r.exit()!=0)throw new Exception(r.output());return Path.of(r.output().strip());}
 private static Map<String,String> editors(Path gitDir,Path state)throws Exception{
  boolean win=System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
  String java=Path.of(System.getProperty("java.home"),"bin",win?"java.exe":"java").toString();
  String cp=Path.of(RebaseEditor.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
  return Map.of("GIT_SEQUENCE_EDITOR",quote(state.resolve(win?"sequence.cmd":"sequence.sh").toString()),"GIT_EDITOR",quote(java)+" -cp "+quote(cp)+" icu.silencis.git.RebaseEditor "+quote(gitDir.toString())+" "+quote(state.resolve("messages.properties").toString()));
 }
 public static GitEngine.Result start(String git,Path dir,String base,String todo,Properties messages,GitEngine.Job job,Consumer<String> out)throws Exception{
  Path gitDir=gitDir(git,dir);Path state=gitDir.resolve("silencis-rebase-plan");
  if(Files.exists(gitDir.resolve("rebase-merge"))||Files.exists(gitDir.resolve("rebase-apply")))throw new Exception("已有变基正在进行，请先继续或取消");
  Files.createDirectories(state);Path plan=state.resolve("plan.txt");Files.writeString(plan,todo,StandardCharsets.UTF_8);
  try(var writer=Files.newBufferedWriter(state.resolve("messages.properties"),StandardCharsets.UTF_8)){messages.store(writer,"");}
  boolean win=System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
  Path script=state.resolve(win?"sequence.cmd":"sequence.sh");
  String code=win?"@echo off\r\ncopy /Y \""+plan+"\" \"%~1\" >nul\r\n":"#!/bin/sh\ncp "+quote(plan.toString())+" \"$1\"\n";
  Files.writeString(script,code,StandardCharsets.UTF_8);if(!win)script.toFile().setExecutable(true,true);
  try{return job.run(git,dir,List.of("rebase","-i",base),editors(gitDir,state),out,600);}finally{cleanup(gitDir,state);}
 }
 public static GitEngine.Result resume(String git,Path dir,List<String> args,GitEngine.Job job,Consumer<String> out)throws Exception{
  Path gitDir=gitDir(git,dir),state=gitDir.resolve("silencis-rebase-plan");
  try{return job.run(git,dir,args,Files.exists(state.resolve("messages.properties"))?editors(gitDir,state):Map.of(),out,600);}finally{cleanup(gitDir,state);}
 }
 private static void cleanup(Path gitDir,Path state)throws Exception{
  if(Files.exists(gitDir.resolve("rebase-merge"))||Files.exists(gitDir.resolve("rebase-apply")))return;
  for(String name:List.of("plan.txt","messages.properties","sequence.cmd","sequence.sh"))Files.deleteIfExists(state.resolve(name));
  Files.deleteIfExists(state);
 }
}
