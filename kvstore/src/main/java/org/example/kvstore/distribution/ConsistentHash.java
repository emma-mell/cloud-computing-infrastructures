package org.example.kvstore.distribution;

import org.jgroups.Address;
import org.jgroups.View;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

public class ConsistentHash implements Strategy{

    private TreeSet<Integer> ring;
    private Map<Integer,Address> addresses;

    public ConsistentHash(View view){
    	ring = new TreeSet<>();
    	addresses = new HashMap<>();
    	for (Address a : view.getMembers()) {
    		addresses.put(a.hashCode(), a);
    		ring.add(a.hashCode());
    	}
    }

    @Override
    public Address lookup(Object key){
    	Integer idBucket = ring.ceiling(key.hashCode());
    	if (idBucket == null) {
    		return addresses.get(ring.first());
    	}
    	return addresses.get(idBucket);
    }

}
