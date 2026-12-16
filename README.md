# Git 图形操作使用说明

本插件用于 IntelliJ IDEA / WebStorm 等 JetBrains IDE，通过菜单和表单执行 Git 操作。下面的命令用于解释菜单背后的行为，使用插件时无需手动输入。

## 安装与打开

安装本机 Git 后，在 IDE 的 **Settings → Plugins → 齿轮 → Install Plugin from Disk** 中选择 `build/distributions/git-graphical-tools-1.0.0.zip`，按提示重启。没有安装包时，可按文末步骤自行打包。

入口：顶部 **Git → Git 图形操作**、**Tools → Git 图形操作**，或项目文件/目录右键 → **Git 图形操作**。

1. 打开项目或选中文件、目录，进入菜单。插件自动向上定位最近的 Git 仓库，也支持 worktree。
2. 选择操作，在表单中选择文件、分支、提交或标签，填写名称、提交说明等。
3. 核对操作后执行，在结果窗口查看输出；结果可保存为文件。

Git 程序使用已保存的路径，未设置时使用 PATH 中的 `git`。网络操作沿用本机 Git 的 SSH 或凭据管理器；插件不保存密码，也不接受终端交互输入。

## 先理解几个概念

- **工作区**：当前磁盘上的文件，编辑代码发生在这里。
- **暂存区**：准备随下一次提交保存的内容；`add` 把修改放入暂存区。
- **提交**：保存到本地历史的版本；`commit` 不会自动上传，上传使用 `push`。
- **HEAD**：当前检出的提交；`HEAD~1` 表示它的第一个父提交，通常是上一次提交。
- **origin**：远程仓库的常用名称。下表中写明 `origin` 的操作针对这个远程。
- **已跟踪文件**：已纳入 Git 管理的文件；新建但尚未添加的文件属于未跟踪文件。

## 日常操作示例

修改代码后，先用“查看状态”和差异菜单核对内容，再“选择文件加入下次提交”，填写说明后“提交”，最后“推送”。第一次推送新分支可用“推送并关联分支”。

同步协作代码时，先提交或临时收起本地修改，再拉取远程更新。出现冲突后，先在 IDE 中解决并将文件加入暂存区，再执行对应的继续操作；普通合并冲突解决后使用提交完成。

临时切换任务时，可先收起修改，再切换分支，回来后恢复记录。新文件也需要收起时，选择包含新增文件的操作。

## 命令用途速查

`{…}` 表示在表单中选择或填写的参数，不能原样当作实际值。文件参数前的 `--` 用于区分选项和文件路径。标为“插件内操作”的功能由图形界面处理，不是可直接执行的 Git 命令。

### 配置

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 设置全局用户名 | `git config --global user.name {姓名}` |
| 设置全局邮箱 | `git config --global user.email {邮箱}` |
| 查看所有配置 | `git config --list` |
| 设置默认编辑器 | `git config --global core.editor {编辑器}` |

### 创建与克隆仓库

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 初始化本地仓库 | `git init` |
| 克隆仓库 | `git clone {仓库地址} {目标目录}` |
| 克隆指定分支 | `git clone -b {分支} {仓库地址} {目标目录}` |

### 准备与提交修改

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 查看状态 | `git status` |
| 简洁状态（?? 为未跟踪） | `git status -s` |
| 将当前目录的修改和新增文件加入下次提交 | `git add .` |
| 将已管理文件的修改和删除加入下次提交 | `git add -u` |
| 提交 | `git commit -m {提交说明}` |
| 提交已管理文件的修改和删除（不含新增文件） | `git commit -am {说明}` |
| 修改最近一次提交 | `git commit --amend -m {提交说明}` |
| 选择文件加入下次提交 | `git add -- {文件}` |

### 查看状态与差异

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 查看尚未加入下次提交的修改 | `git diff` |
| 查看已准备好、将随下次提交保存的修改 | `git diff --staged` |
| 查看自上次提交后的全部修改 | `git diff HEAD` |
| 比较分支 | `git diff {分支1} {分支2}` |
| 比较提交 | `git diff {提交1} {提交2}` |

### 分支操作

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 列出本地分支 | `git branch` |
| 列出所有分支（含远程） | `git branch -a` |
| 列出分支及最后提交 | `git branch -v` |
| 取消合并 | `git merge --abort` |
| 创建分支 | `git branch {分支}` |
| 删除已合并分支 | `git branch -d {分支}` |
| 强制删除分支 | `git branch -D {分支}` |
| 切换分支（checkout） | `git checkout {分支}` |
| 创建并切换（checkout） | `git checkout -b {分支}` |
| 切换分支 | `git switch {分支}` |
| 创建并切换 | `git switch -c {分支}` |
| 合并分支 | `git merge --no-edit {分支}` |
| 将当前分支的提交接到另一分支之后（变基） | `git rebase {分支}` |
| 复制指定提交的修改到当前分支 | `git cherry-pick --no-edit {提交}` |
| 交互式变基（图形编排） | 插件内操作 |
| 继续变基 | `git rebase --continue` |
| 取消变基 | `git rebase --abort` |
| 跳过变基中的当前提交 | `git rebase --skip` |
| 继续摘取提交 | `git cherry-pick --continue` |
| 取消摘取提交 | `git cherry-pick --abort` |

### 远程仓库

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 查看远程地址 | `git remote -v` |
| 移除远程地址配置（不删除服务器仓库） | `git remote remove origin` |
| 拉取远程更新（不合并） | `git fetch` |
| 拉取所有远程 | `git fetch --all` |
| 拉取并合并 | `git pull` |
| 下载远程更新，再接上本地提交（变基） | `git pull --rebase` |
| 推送 | `git push` |
| 强制推送（远程有未获取的新提交时拒绝） | `git push --force-with-lease` |
| 添加远程 | `git remote add origin {仓库地址}` |
| 修改远程地址 | `git remote set-url origin {仓库地址}` |
| 推送并关联分支 | `git push -u origin {分支}` |
| 删除远程分支 | `git push origin --delete {分支}` |

### 查看历史

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 提交历史 | `git log` |
| 简洁一行显示 | `git log --oneline` |
| 图形化简洁历史 | `git log --oneline --graph --all` |
| 按作者筛选 | `git log --author={作者}` |
| 按时间筛选 | `git log --since={开始日期}` |
| 查看所有操作记录（找回误删） | `git reflog` |
| 文件历史 | `git log -p -- {文件}` |
| 提交详情 | `git show {提交}` |
| 查看每行代码最后由谁、在哪次提交修改 | `git blame -- {文件}` |

### 撤销与回退

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 撤销提交，改动保留在暂存区 | `git reset --soft HEAD~1` |
| 撤销提交，改动保留在工作区（默认） | `git reset --mixed HEAD~1` |
| 撤销提交并丢弃改动（危险） | `git reset --hard HEAD~1` |
| 撤销文件修改 | `git restore -- {文件}` |
| 将文件移出下次提交（保留本地修改） | `git restore --staged -- {文件}` |
| 恢复指定版本 | `git restore --source={提交} -- {文件}` |
| 回退指定提交并丢弃修改 | `git reset --hard {提交}` |
| 新增一条提交，抵消指定提交的修改 | `git revert --no-edit {提交}` |
| 继续反向提交 | `git revert --continue` |
| 取消反向提交 | `git revert --abort` |

### 临时收起修改（Stash）

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 收起已管理文件的修改，稍后恢复 | `git stash` |
| 收起修改和新增文件，稍后恢复 | `git stash -u` |
| 查看已收起的修改记录 | `git stash list` |
| 恢复最近收起的修改，成功后移除记录 | `git stash pop` |
| 恢复最近收起的修改，保留记录 | `git stash apply` |
| 选择记录并恢复修改（保留记录） | `git stash apply {暂存引用}` |
| 丢弃最近收起的修改记录 | `git stash drop` |
| 丢弃所有收起的修改记录 | `git stash clear` |
| 选择并丢弃一条收起的修改记录 | `git stash drop {暂存引用}` |
| 选择记录恢复修改，成功后移除记录 | `git stash pop {暂存引用}` |

### 标签

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 列出标签 | `git tag` |
| 给当前提交添加版本标记 | `git tag {标签}` |
| 给当前提交添加带说明的版本标记 | `git tag -a {标签} -m {说明}` |
| 查看标签详情 | `git show {标签}` |
| 推送单个标签 | `git push origin {标签}` |
| 推送所有标签 | `git push origin --tags` |
| 删除本地标签 | `git tag -d {标签}` |
| 删除远程标签 | `git push origin --delete {标签}` |

### 查看与清理未纳入版本管理的文件

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 只列出未跟踪文件 | `git ls-files --others --exclude-standard` |
| 预览将要删除的文件（安全，不实际删除） | `git clean -nd` |
| 删除未跟踪的文件和目录 | `git clean -fd` |
| 连 .gitignore 忽略的文件也一起删 | `git clean -fdx` |
| 选择未跟踪文件并删除（图形交互） | 插件内操作 |

### 排查问题与仓库维护

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 二分查找引入 bug 的提交 | `git bisect start` |
| 垃圾回收，压缩仓库 | `git gc` |
| 检查仓库完整性 | `git fsck` |
| 标记正常提交 | `git bisect good {提交}` |
| 标记异常提交 | `git bisect bad {提交}` |
| 在另一目录检出分支（共享仓库历史） | `git worktree add {目录} {分支}` |
| 导出 ZIP 归档 | `git archive --format=zip --output={输出文件} HEAD` |
| 结束二分查找并恢复分支 | `git bisect reset` |

### 停止版本管理与本地文件标记

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 停止管理文件（保留本地，下次提交从仓库删除） | `git rm --cached -- {文件}` |
| 停止管理目录（保留本地，下次提交从仓库删除） | `git rm -r --cached -- {目录}` |
| 减少文件改动检查（assume-unchanged） | `git update-index --assume-unchanged -- {文件}` |
| 恢复文件改动检查（取消 assume-unchanged） | `git update-index --no-assume-unchanged -- {文件}` |
| 标记文件可在工作区缺省（skip-worktree） | `git update-index --skip-worktree -- {文件}` |
| 取消工作区缺省标记（取消 skip-worktree） | `git update-index --no-skip-worktree -- {文件}` |
| 查看设置了 skip-worktree 的文件 | 插件内操作 |
| 查看设置了 assume-unchanged 的文件 | 插件内操作 |

### PowerShell 替代命令

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 文本筛选（区分大小写） | 插件内操作 |
| 文本筛选（忽略大小写） | 插件内操作 |
| 查看前 N 行 | 插件内操作 |
| 查看后 N 行 | 插件内操作 |
| 统计行数 | 插件内操作 |

### 危险命令警示

| 菜单 / 用途 | 对应命令 |
| --- | --- |
| 强制推送（覆盖远程历史） | `git push --force` |

## 容易混淆的操作与注意事项

- **add / commit / push**：分别是准备提交、保存本地版本、上传远程。`add .` 处理当前目录范围内的新增、修改和删除；`add -u` 只处理已跟踪文件；`commit -am` 自动暂存并提交已跟踪文件的修改和删除，不包含新文件。
- **diff**：默认比较工作区和暂存区；`--staged` 比较暂存区和 HEAD；`diff HEAD` 比较工作区和 HEAD，不展示未跟踪文件内容。比较两个分支或提交展示两个版本的内容差异。
- **fetch / pull**：fetch 更新远程跟踪信息，不合并到当前分支；pull 获取更新后整合到当前分支。`pull --rebase` 使用变基重放本地提交。
- **merge / rebase / cherry-pick**：合并将另一分支整合到当前分支；变基将当前分支的提交重放到选定分支之后，会改变提交编号；摘取只复制所选提交的修改。
- **交互式变基**：在表格中排序，选择保留、修改说明、合并、丢弃说明合并、删除或暂停编辑。合并动作将提交合入前一条；丢弃说明合并保留改动但舍弃该条说明。仅支持线性提交范围；修改说明需编辑说明列。暂停后可修改最近一次提交，再继续变基。
- **continue / abort / skip**：继续用于冲突解决或编辑完成后推进操作；取消用于退出当前操作；跳过变基会舍弃当前正在重放的提交，请先确认它的修改不再需要。
- **restore / reset / revert**：restore 恢复文件内容；取消暂存保留工作区修改。指定版本恢复只替换工作区文件，想保存为新版本还需 add 和 commit。reset 移动当前分支位置；soft 保留暂存和工作区，mixed 重置暂存但保留工作区，hard 会覆盖暂存区和工作区，可能丢失修改。revert 新增抵消提交，适合撤销已共享的提交。
- **amend**：把当前暂存内容和新说明合入最近一次提交，会改变提交编号；暂存区为空时通常只改说明。已经推送的提交需与协作者协调后再改写。
- **stash apply / pop / drop**：apply 恢复但保留记录；pop 在恢复成功后删除记录，冲突时通常保留记录；drop 和 clear 删除收起的记录。`stash -u` 包含未跟踪文件，但不包含忽略文件。
- **删除与强制推送**：强制删除分支可能丢失未合并提交的分支引用。普通强推可能覆盖他人的远程提交；`--force-with-lease` 会根据本地掌握的远程引用检查远程是否发生变化，但仍会改写远程历史。
- **clean**：先运行预览。`-fd` 删除未跟踪文件和目录；`-fdx` 还会删除忽略文件，例如构建产物和本地配置。这些文件通常无法通过 Git 找回。
- **停止跟踪**：`rm --cached` 保留本地文件，并把仓库中的删除加入暂存区，提交后生效；需要避免再次添加时，还应配置 `.gitignore`。
- **文件标记**：assume-unchanged 用于减少改动检查；skip-worktree 用于标记工作区可缺省的文件。两者仅本地生效，都不等于取消跟踪，也不是永久保护本地配置修改的机制。
- **标签与归档**：标签用于标记版本，普通推送不一定上传标签，需使用标签推送菜单。ZIP 归档导出 HEAD 中已提交的文件，不包含尚未提交的修改。
- **bisect**：开始后二分定位问题，分别标记已知正常和异常的提交，再对检出的版本测试并继续标记；结束时 reset 恢复原分支。
- **reflog / gc / fsck**：reflog 查看本地引用移动记录，可辅助查找误操作前的提交；gc 清理和压缩仓库；fsck 检查对象与引用完整性，不会自动修复所有问题。
- **文本处理**：在插件中对输入文本按是否包含指定文字筛选、取前后 N 行或统计行数，不执行 shell 管道。

同一目录同一时间只运行一个插件操作。取消执行只停止后续工作，不会回滚已经完成的修改。输出采集上限为 2 MB，结果窗口保留最近约 40 万字符，历史较大时请先筛选。

## 自行打包与验证

需要安装 Git、JDK 17 或更新版本，以及本机 IntelliJ IDEA / WebStorm 2024.1 或更新版本。构建不下载 IDE SDK，也不需要 Gradle。

在当前项目目录打开 PowerShell，执行：

```powershell
.\build-plugin.ps1 -IdeHome 'D:\IntelliJ IDEA 2024.1.3' -JdkHome 'C:\Program Files\Java\jdk-17'
```

如果执行策略阻止脚本，可对这一次启动使用：

```powershell
powershell -ExecutionPolicy Bypass -File .\build-plugin.ps1 -IdeHome 'D:\IntelliJ IDEA 2024.1.3' -JdkHome 'C:\Program Files\Java\jdk-17'
```

脚本先编译、运行临时仓库集成测试，成功后输出：

`build\distributions\git-graphical-tools-1.0.0.zip`

在 IDE 中：**Settings → Plugins → 齿轮 → Install Plugin from Disk**，选择 ZIP，按 IDE 提示重启。

只编译和测试，不生成 ZIP：

```powershell
.\build-plugin.ps1 -VerifyOnly
```

`-IdeHome` 指定 IDE 安装根目录，`-JdkHome` 指定 JDK 根目录，`-VerifyOnly` 表示只编译和运行测试、不生成 ZIP。路径不同需替换示例值；验证命令也可同时传入这两个路径参数。`ExecutionPolicy Bypass` 仅对这次 PowerShell 进程放宽脚本执行策略。

也提供 Gradle 离线 SDK 配置，可用本机 Gradle（JDK 17）执行 `gradle -PideHome="D:/IntelliJ IDEA 2024.1.3" buildPlugin`。推荐使用 PowerShell 脚本，因为它同时执行集成测试。Gradle 构建脚本不包含 wrapper。

