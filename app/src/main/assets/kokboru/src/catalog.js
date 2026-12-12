(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  var RARITY_META = {
    realistic: { label: 'Реалистичная', color: '#94a3b8' },
    rare: { label: 'Редкая', color: '#38bdf8' },
    premium: { label: 'Премиум', color: '#a855f7' },
    exclusive: { label: 'Эксклюзивная', color: '#f59e0b' },
    seasonal: { label: 'Сезонная', color: '#10b981' },
    limited: { label: 'Limited Edition', color: '#ef4444' }
  };

  // 6 Realistic Steeds with balanced 6-stat profiles (scaled out of 100)
  var HORSES_CATALOG = [
    {
      id: 'argymak_bay',
      name: 'Аргымак Гнедой',
      breed: 'Кыргызская порода · Универсал',
      baseModel: 'horseBay',
      legacyFile: 'horse.glb',
      defaultSkinId: 'realistic_bay',
      rarity: 'realistic',
      priceCoins: 0,
      priceTulpars: 0,
      desc: 'Выносливый гнедой скакун со сбалансированной скоростью, устойчивостью и лёгким управлением.',
      stats: { speed: 78, acceleration: 80, stamina: 84, agility: 82, stability: 80, staminaRecovery: 82 }
    },
    {
      id: 'tulpar_buckskin',
      name: 'Тулпар Буланый',
      breed: 'Степной Тулпар · Нападающий',
      baseModel: 'horseBuckskin',
      legacyFile: 'horse_buckskin.glb',
      defaultSkinId: 'realistic_buckskin',
      rarity: 'realistic',
      priceCoins: 0,
      priceTulpars: 0,
      desc: 'Золотисто-буланый скакун с высоким рывком и цепкой манёвренностью у Тай-казана.',
      stats: { speed: 83, acceleration: 85, stamina: 76, agility: 86, stability: 75, staminaRecovery: 78 }
    },
    {
      id: 'ak_boz_legend',
      name: 'Ак-Боз Ат (Серебристый)',
      breed: 'Тянь-Шаньский жеребец · Лидер',
      baseModel: 'horseReferee',
      legacyFile: 'horse_bay',
      defaultSkinId: 'rare_ak_boz',
      rarity: 'rare',
      priceCoins: 2400,
      priceTulpars: 0,
      desc: 'Светло-серебристый горный скакун с мощным корпусом и уверенной устойчивостью в силовой борьбе.',
      stats: { speed: 82, acceleration: 78, stamina: 88, agility: 79, stability: 90, staminaRecovery: 84 }
    },
    {
      id: 'kara_bayir',
      name: 'Кара-Байыр (Вороной)',
      breed: 'Тяжёлый жекеме-жеке · Таран',
      baseModel: 'horseBay',
      legacyFile: 'horse.glb',
      defaultSkinId: 'rare_kara_bayir',
      rarity: 'rare',
      priceCoins: 3200,
      priceTulpars: 0,
      desc: 'Мощный вороной конь для таранов и удержания улака под плотным прессингом защитников.',
      stats: { speed: 79, acceleration: 82, stamina: 86, agility: 76, stability: 95, staminaRecovery: 80 }
    },
    {
      id: 'toru_steppe',
      name: 'Тору Ала-Тоо',
      breed: 'Высокогорный рысак · Премиум',
      baseModel: 'horseBuckskin',
      legacyFile: 'horse_buckskin.glb',
      defaultSkinId: 'premium_toru',
      rarity: 'premium',
      priceCoins: 0,
      priceTulpars: 35,
      desc: 'Высокая максимальная скорость на прямом прорыве и быстрое восстановление дыхания на высоте.',
      stats: { speed: 91, acceleration: 88, stamina: 82, agility: 85, stability: 78, staminaRecovery: 90 }
    },
    {
      id: 'altai_dapple',
      name: 'Көк-Дөң (Серый в яблоках)',
      breed: 'Элитная селекция · Эксклюзив',
      baseModel: 'horseBay',
      legacyFile: 'horse.glb',
      defaultSkinId: 'exclusive_dapple',
      rarity: 'exclusive',
      priceCoins: 0,
      priceTulpars: 65,
      desc: 'Быстрый разворот на полном скаку и элитный баланс скорости и устойчивости.',
      stats: { speed: 90, acceleration: 89, stamina: 87, agility: 92, stability: 86, staminaRecovery: 88 }
    }
  ];

  var HORSE_SKINS_CATALOG = [
    {
      id: 'realistic_bay',
      name: 'Классический гнедой',
      rarity: 'realistic',
      priceCoins: 0,
      priceTulpars: 0,
      coatHex: '#ffffff',
      maneHex: '#181412',
      blanketPrimary: '#991b1b',
      blanketTrim: '#eab308',
      desc: 'Натуральный гнедой окрас с тёмной гривой и традиционным шырдаком.'
    },
    {
      id: 'realistic_buckskin',
      name: 'Степной буланый',
      rarity: 'realistic',
      priceCoins: 0,
      priceTulpars: 0,
      coatHex: '#f6ead7',
      maneHex: '#1e1915',
      blanketPrimary: '#1e3a8a',
      blanketTrim: '#facc15',
      desc: 'Естественный золотисто-буланый окрас с контрастной чёрной гривой.'
    },
    {
      id: 'rare_ak_boz',
      name: 'Ак-Боз Серебро',
      rarity: 'rare',
      priceCoins: 950,
      priceTulpars: 0,
      coatHex: '#e6eaef',
      maneHex: '#cbd5e1',
      blanketPrimary: '#0369a1',
      blanketTrim: '#f8fafc',
      desc: 'Серебристо-белая шерсть горного скакуна и лазурный войлочный чепрак.'
    },
    {
      id: 'rare_kara_bayir',
      name: 'Вороной Кара-Байыр',
      rarity: 'rare',
      priceCoins: 1100,
      priceTulpars: 0,
      coatHex: '#3f3f46',
      maneHex: '#09090b',
      blanketPrimary: '#18181b',
      blanketTrim: '#d4a24c',
      desc: 'Глубокий антрацитовый окрас вороного коня с латунной отделкой сбруи.'
    },
    {
      id: 'premium_toru',
      name: 'Огненно-рыжий Тору',
      rarity: 'premium',
      priceCoins: 0,
      priceTulpars: 18,
      coatHex: '#d98a5b',
      maneHex: '#7c2d12',
      blanketPrimary: '#7f1d1d',
      blanketTrim: '#fde047',
      desc: 'Насыщенный медно-каштановый окрас с парадной красно-золотой попоной.'
    },
    {
      id: 'exclusive_dapple',
      name: 'Серый в яблоках «Түндүк»',
      rarity: 'exclusive',
      priceCoins: 0,
      priceTulpars: 28,
      coatHex: '#cbd5e1',
      maneHex: '#475569',
      blanketPrimary: '#064e3b',
      blanketTrim: '#facc15',
      desc: 'Благородный стальной тон с контрастной серебряной гривой.'
    },
    {
      id: 'seasonal_nooruz',
      name: 'Нооруз · Изумрудный чепрак',
      rarity: 'seasonal',
      priceCoins: 1450,
      priceTulpars: 0,
      coatHex: '#ecd2b3',
      maneHex: '#2b1910',
      blanketPrimary: '#047857',
      blanketTrim: '#fbbf24',
      desc: 'Сезонная весенняя сбруя к празднику Нооруз с бирюзовой отделкой.'
    },
    {
      id: 'limited_manas_gold',
      name: 'Золотой Ала-Тоо · Limited',
      rarity: 'limited',
      priceCoins: 0,
      priceTulpars: 45,
      iapSku: 'kokboru_bundle_limited',
      limitedTotalStock: 500,
      limitedRemainingStock: 412,
      releaseWindow: 'Сезон 2026',
      coatHex: '#e7c288',
      maneHex: '#1f1610',
      blanketPrimary: '#450a0a',
      blanketTrim: '#fcd34d',
      desc: 'Ограниченный тираж 500 экз.: парадный золотой чепрак и тёмно-золотой отлив.'
    }
  ];

  // Unified client catalog fallback (live updates synced from Firestore /catalog_items)
  var DEFAULT_SHOP_ITEMS = [
    { itemId: 'ak_boz_legend', category: 'horse', rarity: 'rare', title: 'Ак-Боз Ат (Жеребец)', description: 'Горный серебристый скакун с высокой устойчивостью.', coinPrice: 2400, tulparPrice: 0 },
    { itemId: 'kara_bayir', category: 'horse', rarity: 'rare', title: 'Кара-Байыр (Вороной)', description: 'Мощный вороной боец для таранов и удержания улака.', coinPrice: 3200, tulparPrice: 0 },
    { itemId: 'toru_steppe', category: 'horse', rarity: 'premium', title: 'Тору Ала-Тоо', description: 'Высокоскоростной рысак (91 скорость, 90 восстановление).', coinPrice: 0, tulparPrice: 35 },
    { itemId: 'altai_dapple', category: 'horse', rarity: 'exclusive', title: 'Көк-Дөң (Эксклюзив)', description: 'Максимальная манёвренность (92) и баланс для турниров.', coinPrice: 0, tulparPrice: 65 },
    { itemId: 'rare_ak_boz', category: 'horse_skin', rarity: 'rare', title: 'Окрас «Ак-Боз Серебро»', description: 'Серебристая масть и лазурный шырдак.', coinPrice: 950, tulparPrice: 0 },
    { itemId: 'seasonal_nooruz', category: 'horse_skin', rarity: 'seasonal', title: 'Нооруз · Изумрудный чепрак', description: 'Сезонная весенняя попона и орнамент оюу.', coinPrice: 1450, tulparPrice: 0 },
    { itemId: 'limited_manas_gold', category: 'horse_skin', rarity: 'limited', title: 'Золотой Ала-Тоо (Limited)', description: 'Ограниченная серия 500 экз. с парадной сбруей.', coinPrice: 0, tulparPrice: 45, iapSku: 'kokboru_bundle_limited', limitedTotalStock: 500, limitedRemainingStock: 412 },
    { itemId: 'nat_black_gold', category: 'kit', rarity: 'premium', title: 'Форма «Манас Элита»', description: 'Чёрно-золотой комплект с латунным орнаментом.', coinPrice: 950, tulparPrice: 0 },
    { itemId: 'hist_baatyr', category: 'kit', rarity: 'exclusive', title: 'Форма «Эпос Баатыр»', description: 'Исторический чапан с бронзовым поясом кемер.', coinPrice: 1500, tulparPrice: 0 },
    { itemId: 'kokboru_tulpar_50', category: 'bundle', rarity: 'rare', title: 'Набор: 50 Тулпаров', description: 'Пополнение премиальной валюты для редких скакунов.', coinPrice: 0, tulparPrice: 0, iapSku: 'kokboru_tulpar_50' }
  ];

  var HUD_LAYOUT_PRESETS = {
    standard: { label: 'Стандарт', joy: { x: 0, y: 0 }, act: { x: 0, y: 0 }, scale: 1.0 },
    compact: { label: 'Компактный', joy: { x: -10, y: 12 }, act: { x: 10, y: 12 }, scale: 0.85 },
    ergonomic: { label: 'Эргономичный', joy: { x: 24, y: -18 }, act: { x: -24, y: -18 }, scale: 1.05 },
    esports: { label: 'Киберспорт', joy: { x: 18, y: -24 }, act: { x: -18, y: -24 }, scale: 1.15 }
  };

  Kokboru.RARITY_META = RARITY_META;
  Kokboru.HORSES_CATALOG = HORSES_CATALOG;
  Kokboru.HORSE_SKINS_CATALOG = HORSE_SKINS_CATALOG;
  Kokboru.DEFAULT_SHOP_ITEMS = DEFAULT_SHOP_ITEMS;
  Kokboru.HUD_LAYOUT_PRESETS = HUD_LAYOUT_PRESETS;

  Kokboru.getHorseById = function (idOrFile) {
    for (var i = 0; i < HORSES_CATALOG.length; i++) {
      if (HORSES_CATALOG[i].id === idOrFile || HORSES_CATALOG[i].legacyFile === idOrFile) {
        return HORSES_CATALOG[i];
      }
    }
    return HORSES_CATALOG[0];
  };

  Kokboru.getHorseSkinById = function (id) {
    for (var i = 0; i < HORSE_SKINS_CATALOG.length; i++) {
      if (HORSE_SKINS_CATALOG[i].id === id) return HORSE_SKINS_CATALOG[i];
    }
    return HORSE_SKINS_CATALOG[0];
  };
})(window);
