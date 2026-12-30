# ExecPlan • 3.0.0 local
## Purpose / Big Picture
Fornecer o CLI estável e comprovar o bundle Maven sem redistribuir o SDK. Usar o procedimento de reprodução em RETOMADA.md do pacote de revisão, com clones e destinos inéditos.
## Progress
- [x] Conferir Preview 12, hashes e alinhamentos anteriores.
- [x] Construir duas vezes, disponibilizar CLI e homologar plugins e biblioteca.
- [x] Conferir POMs, repositório, consumidores, evidências e limites.
- [x] Validar 20 checksums do kit, efetuar transferência privada e conferir o novo VSIX nos dois auditores.
## Surprises & Discoveries
Downloads continha a Preview 12 com AGENT-2.md em inglês. O kit chegou depois da primeira revisão. A integração atualizou o padrão do gerador para 3.0.0. O CLI mudou somente no manifesto interno.
## Decision Log
Não alterar a extensão nem os ambientes anteriores. Usar builds isolados da base P12, manter a validação de proveniência separada da compatibilidade de SDK e excluir o SDK da montagem. O novo CLI está em Downloads com checksum.
## Outcomes & Retrospective
O ZIP congelado passou com o VSIX de SHA-256 cd650fdb4f611767110af417ce6125d8f56b8be7ba4ef95e047133624889dce2. Em caso de divergência bloquear e repetir em caminho novo.
## Editorial Report
### Editorial Summary
O Tooling migrou para 3.0.0 mantendo os bytes executáveis do CLI e o TCZ da biblioteca.
### Original Plan versus Actual Outcome
A homologação automatizada terminou. Transferência confirmada pelo retorno do VSIX e pela conferência cruzada.
### What Changed
A versão coordenada passou a 3.0.0 no Java e nos plugins. Os dois POMs do KnowCodeXML usam o plugin estável.
### Decisions and Trade-offs
O SDK é resolvido externamente. O VSIX anterior continua independente do bundle local.
### Unexpected Problems and Discoveries
O VSIX anterior foi rejeitado por conter o companion beta. O novo passou com o CLI 3.0.0.
### Validation and Measurable Results
Onze coordenadas, 46 primários, 184 checksums, duas reconstruções iguais e 134 testes por construção. Dez consumidores por SDK.
### Useful Evidence and Examples
A comparação de JARs localiza as mudanças no manifesto do CLI e no POM da biblioteca. Os arquivos matrix.csv identificam cada destino.
### Limitations, Remaining Work, and Open Questions
A identidade do VSIX foi verificada. A experiência de uso do editor, dispositivos físicos e publicação são etapas distintas.
### Possible Article Angles
Como provar uma transição de versão sem alteração de classes.
### Suggested Narrative
Partir do CLI congelado e verificar o TCZ nos pacotes das duas versões de SDK.
### Claims Requiring Human Review
A disponibilidade pública e a homologação manual da extensão dependem de confirmação própria.

Revisão de 30/12/2026 UTC após as duas montagens e as sondas nativas.

Revisão complementar após a chegada do kit e a confirmação da identidade do VSIX. Evidências em tc-final300/homologado/complemento.
