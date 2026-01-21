package com.hmdp;

import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.service.IShopService;
import com.hmdp.service.impl.ShopServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RedisIdWorker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@SpringBootTest
class HmDianPingApplicationTests {
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    public ShopServiceImpl shopService;
    @Autowired
    private CacheClient cacheClient;
    @Autowired
    private RedisIdWorker redisIdWorker;
    @Test
    public void test01(){
        shopService.saveShop2Redis(1L, 10L);
    }
    @Test
    public void test02(){
        //数据预热
        shopService.saveShop2Redis(2L, 20L);
        Shop shop = cacheClient.queryWithLogicalExpire(RedisConstants.CACHE_SHOP_KEY, RedisConstants.LOCK_SHOP_KEY,
                2L, Shop.class, shopService::getById, RedisConstants.CACHE_SHOP_TTL, TimeUnit.SECONDS);
        if (shop == null) {
            System.out.println("店铺不存在");
        }
        System.out.println(shop);
    }
    @Test
    public void test03(){
        long id = redisIdWorker.nextId("order");
        System.out.println(id);
        //0111 1001 0101 1001 0000 1111 1000 0000 0000 0000 0000 0000 0000 0000 0001
        //01111001 01011001 00001111 10000000 000000000 000000000 0000000001
    }
    @Test
    public void loadShopData2Redis(){
        List<Shop> list = shopService.list();
        Map<Long, List<Shop>> map = list.stream().collect(Collectors.groupingBy(Shop::getTypeId));
        for (Map.Entry<Long, List<Shop>> entry : map.entrySet()){
            //类型id
            Long typeId = entry.getKey();
            //商铺信息
            List<Shop> value = entry.getValue();
            //将数据添加到redis
            /*for (Shop shop : value){
                stringRedisTemplate.opsForGeo().add(RedisConstants.SHOP_GEO_KEY + typeId, new Point(shop.getX(), shop.getY()), shop.getId().toString());
            }*/
            List<RedisGeoCommands.GeoLocation<String>> locations = new ArrayList<>(value.size());
            for(Shop shop : value){
                locations.add(new RedisGeoCommands.GeoLocation<>(shop.getId().toString(), new Point(shop.getX(), shop.getY())));
            }

            stringRedisTemplate.opsForGeo().add(RedisConstants.SHOP_GEO_KEY + typeId, locations);

        }
    }

    @Test
    public void testHyperLogLog(){
        String[] values = new String[1000];
        for (int i = 0; i < 1000000; i++) {
            //模拟1000000用户数据
            int j = i % 1000;
            values[j] = "user_" + i;
            if(j == 999){
                //发送到redis
                stringRedisTemplate.opsForHyperLogLog().add("hl:user:uniqueCount", values);
            }
        }

        Long size = stringRedisTemplate.opsForHyperLogLog().size("hl:user:uniqueCount");
        System.out.println(size);
    }

}
