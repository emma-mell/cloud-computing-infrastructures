package org.example.kvstore;

import org.example.kvstore.cmd.Command;
import org.example.kvstore.cmd.CommandFactory;
import org.example.kvstore.distribution.ConsistentHash;
import org.example.kvstore.distribution.Strategy;
import org.jgroups.Address;
import org.jgroups.JChannel;
import org.jgroups.Message;
import org.jgroups.ReceiverAdapter;
import org.jgroups.View;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StoreImpl<K,V> extends ReceiverAdapter implements Store<K,V> {

    private String name;
    private Strategy strategy;
    private Map<K,V> data;
    private CommandFactory<K,V> factory;
    private ExecutorService workers;
    private JChannel channel;
    private View view;

    public StoreImpl(String name) {
        this.name = name;
        data = new HashMap<>();
    }

    @Override
    public void open() throws Exception{
        workers = Executors.newCachedThreadPool();

		channel = new JChannel("udp.xml");
		channel.name(name);
		channel.setReceiver(this);
		channel.connect("store");
    }
    
    @Override
    public void viewAccepted(View view) {
    	this.view = view;
    	strategy = new ConsistentHash(view);
    }

    @Override
    public V get(K k) {
    	if (data.containsKey(k)) {
    		return data.get(k);
    	}
    	Address peer = strategy.lookup(k);
    	try {
			this.channel.send(peer, this.factory.newGetCmd(k));
		} catch (Exception e) {
			e.printStackTrace();
		}
    	return null;
    }

    @Override
    public V put(K k, V v) {
    	Address peer = strategy.lookup(k);
    	if (peer.equals(this.channel.getAddress())) {
    		V before = data.get(k);
    	    data.put(k, v);
    	    return before;
    	} else {
    		try {
				this.channel.send(peer, this.factory.newPutCmd(k, v));
			} catch (Exception e) {
				e.printStackTrace();
			}
    	}
    	return null;
    }
    
    public void send(Address dst, Command command) {
    	Message msg = new Message(dst, command);
    	try {
			channel.send(msg);
		} catch (Exception e) {
			e.printStackTrace();
		}
    }
    
    public void receive(Message msg) {
    	Callable<Void> cmdHandler = new Callable<>();
        workers.submit(cmdHandler);
    }

    @Override
    public String toString(){
        return "Store#"+name+"{"+data.toString()+"}";
    }

    @Override
    public void close(){
    }

}
