const fs=require('node:fs')
const path=require('node:path')
const {execFileSync}=require('node:child_process')
module.exports=function compileBaseline(work,java,javaArgs,sources){
  const args=fs.readFileSync(javaArgs,'utf8')
  const cp=args.match(/-cp "([^"]+)"/)[1]
  const files=[]
  for(const [name,source] of Object.entries(sources)){
    const body=source.replaceAll('PostService','BaselinePostService').replace(/class (Public)?PostController/,'class Baseline$1PostController')
      .replace(/^import lombok\..*$/gm,'').replace('@RequiredArgsConstructor','')
    const fields=[...body.matchAll(/(?:public|private) final ([\w.]+) (\w+);/g)]
    const ctor='public '+name+'('+fields.map(([,t,n])=>t+' '+n).join(',')+'){'+fields.map(([,t,n])=>'this.'+n+'='+n+';').join('')+'}'
    const target=path.join(work,name+'.java')
    fs.writeFileSync(target,fields.length?body.slice(0,-1)+ctor+'}':body)
    files.push(target)
  }
  const classes=path.join(work,'classes')
  fs.mkdirSync(classes)
  const norm=s=>'"'+s.replaceAll('\\','/')+'"'
  const params=path.join(work,'compile.args')
  fs.writeFileSync(params,['-encoding UTF-8 -parameters -proc:none -cp',norm(cp),'-d',norm(classes),...files.map(norm)].join('\n'))
  execFileSync(path.join(path.dirname(java),'javac.exe'),['@'+params],{windowsHide:true})
  fs.writeFileSync(javaArgs,args.replace(cp,classes.replaceAll('\\','/')+';'+cp))
}
