/* DADOS DE DEMONSTRAÇÃO (UI/UX). Na fase de backend, substituir por chamadas à API (api.js).
   Listas vazias renderizam os estados vazios automaticamente. */
const IPEE={demo:true,
cats:[{id:'ferramentas',n:'Ferramentas',i:'tool'},{id:'jogos',n:'Jogos',i:'gamepad'},{id:'social',n:'Social',i:'chat'},{id:'entretenimento',n:'Entretenimento',i:'film'},{id:'educacao',n:'Educação',i:'book'}],
devs:[
{id:'d1',user:'novaforge',studio:'Nova Forge Studio',rating:4.8},{id:'d2',user:'pixelbrasa',studio:'Pixel Brasa Games',rating:4.6},
{id:'d3',user:'orbita',studio:'Órbita Labs',rating:4.4},{id:'d4',user:'lumina',studio:'Lumina Apps',rating:4.7},
{id:'d5',user:'cacto',studio:'Cacto Digital',rating:4.2},{id:'d6',user:'tupi',studio:'Tupi Interactive',rating:4.9}],
apps:[
{id:'a1',n:'Nebula Racer',cat:'jogos',dev:'d2',r:4.7,dl:128000,mb:312,price:20,trial:30,v:'1.4.2',up:'2026-12-10',new:0,d:'Corrida futurista em pistas flutuantes. Personalize sua nave, enfrente rivais e conquiste o topo do ranking global.',perms:['Armazenamento','Internet']},
{id:'a2',n:'Dungeon Pixel',cat:'jogos',dev:'d2',r:4.5,dl:56000,mb:148,price:15,trial:20,v:'2.0.1',up:'2026-12-08',new:0,d:'RPG de masmorras em pixel art com chefes épicos e progressão por classes.',perms:['Armazenamento']},
{id:'a3',n:'Tupi Quest',cat:'jogos',dev:'d6',r:4.9,dl:9400,mb:420,price:0,trial:0,v:'0.9.0',up:'2026-12-12',new:1,d:'Aventura inspirada na fauna e no folclore brasileiro. Gratuito.',perms:['Internet']},
{id:'a4',n:'Skyline Tycoon',cat:'jogos',dev:'d1',r:4.3,dl:34000,mb:205,price:25,trial:45,v:'1.1.0',up:'2026-12-05',new:0,d:'Construa e gerencie uma metrópole. Pague uma vez, sem anúncios.',perms:['Internet']},
{id:'a5',n:'ToolKit Pro',cat:'ferramentas',dev:'d1',r:4.6,dl:210000,mb:18,price:0,trial:0,v:'3.2.0',up:'2026-12-11',new:0,d:'Lanterna, bússola, régua, conversor de unidades e muito mais em um só app leve.',perms:['Câmera','Sensores']},
{id:'a6',n:'ArquivoZip',cat:'ferramentas',dev:'d3',r:4.4,dl:98000,mb:9,price:0,trial:0,v:'1.8.5',up:'2026-11-30',new:0,d:'Compacte e extraia ZIP, RAR e 7z rapidamente.',perms:['Armazenamento']},
{id:'a7',n:'Conecta',cat:'social',dev:'d4',r:4.1,dl:76000,mb:44,price:0,trial:0,v:'5.0.3',up:'2026-12-09',new:0,d:'Converse com amigos, crie grupos e compartilhe momentos.',perms:['Contatos','Câmera','Microfone','Notificações']},
{id:'a8',n:'Roda de Samba',cat:'entretenimento',dev:'d5',r:4.8,dl:41000,mb:63,price:0,trial:0,v:'2.3.0',up:'2026-12-07',new:0,d:'Rádio e playlists de samba e MPB, sem complicação.',perms:['Internet']},
{id:'a9',n:'CineLista',cat:'entretenimento',dev:'d4',r:4.0,dl:22000,mb:27,price:0,trial:0,v:'1.2.0',up:'2026-12-02',new:0,d:'Organize filmes e séries para assistir e acompanhe lançamentos.',perms:['Internet']},
{id:'a10',n:'Matemática Fácil',cat:'educacao',dev:'d3',r:4.7,dl:150000,mb:31,price:0,trial:0,v:'4.1.0',up:'2026-12-01',new:0,d:'Exercícios, explicações passo a passo e provas simuladas.',perms:['Internet']},
{id:'a11',n:'Idiomas em 5 min',cat:'educacao',dev:'d6',r:4.5,dl:67000,mb:52,price:0,trial:0,v:'1.6.2',up:'2026-12-06',new:0,d:'Aprenda inglês e espanhol em lições rápidas diárias.',perms:['Microfone','Internet']},
{id:'a12',n:'Void Arena',cat:'jogos',dev:'d1',r:4.2,dl:3100,mb:512,price:30,trial:30,v:'0.5.0',up:'2026-12-13',new:1,d:'Arena multijogador em gravidade zero. Lançamento recente.',perms:['Internet','Microfone']},
{id:'a13',n:'Foco Total',cat:'ferramentas',dev:'d5',r:4.3,dl:5200,mb:12,price:0,trial:0,v:'1.0.4',up:'2026-12-12',new:1,d:'Cronômetro pomodoro e bloqueio de distrações.',perms:['Notificações']},
{id:'a14',n:'Lumi Chat',cat:'social',dev:'d4',r:4.4,dl:2400,mb:38,price:0,trial:0,v:'0.8.1',up:'2026-12-11',new:1,d:'Mensagens leves com foco em privacidade.',perms:['Contatos','Notificações']}],
events:[
{id:'e1',t:'Lançamento',n:'Void Arena — Lançamento oficial',d:'2026-12-20',app:'a12',x:'Entre na arena no dia do lançamento e ganhe um pacote inicial.'},
{id:'e2',t:'Teste grátis',n:'Fim de semana de testes',d:'2026-12-18',app:'a1',x:'Teste jogos pagos selecionados. Disponível por tempo limitado.'},
{id:'e3',t:'Promoção',n:'Semana dos jogos indie',d:'2026-12-16',app:'a2',x:'Descontos em jogos de estúdios independentes.'},
{id:'e4',t:'Atualização',n:'Nebula Racer 1.5 — novas pistas',d:'2026-12-22',app:'a1',x:'Quatro pistas novas e modo cooperativo.'},
{id:'e5',t:'Desenvolvedor',n:'Live com a Pixel Brasa Games',d:'2026-12-19',app:'a2',x:'Bastidores do desenvolvimento de Dungeon Pixel.'}],
banners:['a1','a3','a12','a5'],
reviewPool:[['Ana','Muito bom, roda liso no meu celular.',5],['Bruno','Gostei bastante, poderia ter mais opções.',4],['Carla','Ótimo custo-benefício.',5]]};
