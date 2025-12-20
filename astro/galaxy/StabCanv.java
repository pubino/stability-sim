package astro.galaxy;

import java.awt.*;
import java.awt.event.*;
import java.applet.*;
import java.awt.image.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.text.*;
import javax.swing.*;

import myutil.*;
import myutil.Format;

class StabCanv extends Canvas implements ActionListener
{
	int n;
	Body[] p;
	double r0;
	double dt;
	int warp;
	double t=0;
	double v_escape;
	double pathx[][], pathy[][];
	double dx[], dy[], dvx[], dvy[], tmpx[], tmpy[];
	int integrator;
	final int ANIMATE=0;
	final int TRAPNEWT=1;
	final int EULER=2;

	double Avx[][];
	double Lxx[][], Lxv[][], Lvx[][], Lvv[][];
	double newLxx[][], newLxv[][], newLvx[][], newLvv[][];

	javax.swing.Timer timer=null;

	double cmax0, cmax;

	public void setParams(
		int n,
		double m[],
		double x[],
		double y[],
		double vx[],
		double vy[],
		double rad[],
		Color  col[],
		double r0,
		double dt,
		int warp,
		double pathx[][],
		double pathy[][],
		int integrator)
	{
	    setBackground(Color.black);
	    if (timer==null) {timer = new javax.swing.Timer (200050, this);}

	    int i, j;

	    this.n = n;
	    p = new Body[n];
	    for (j=0; j<n; j++) p[j] = new Body();

	    for (j=0; j<n; j++) {
		p[j].x = x[j];
		p[j].y = y[j];
		p[j].vx = vx[j];
		p[j].vy = vy[j];
		p[j].rad = rad[j];
		p[j].col = col[j];
		p[j].escaped = false;
	    }

	    cmax = 0.1;
	    this.r0 = r0;
	    this.dt = dt;
	    this.warp = warp;
	    this.pathx = pathx;
	    this.pathy = pathy;
	    this.integrator = integrator;

	    dx = new double[n];
	    dy = new double[n];
	    dvx = new double[n];
	    dvy = new double[n];
	    tmpx = new double[n];
	    tmpy = new double[n];

	    Avx = new double[2*n][2*n];
	    Lxx = new double[2*n][2*n];
	    Lxv = new double[2*n][2*n];
	    Lvx = new double[2*n][2*n];
	    Lvv = new double[2*n][2*n];
	    newLxx = new double[2*n][2*n];
	    newLxv = new double[2*n][2*n];
	    newLvx = new double[2*n][2*n];
	    newLvv = new double[2*n][2*n];

	    for (j=0; j<2*n; j++) {
		Lxx[j][j] = 1;
		Lvv[j][j] = 1;
	    }

	    // if (n<=7) {cmax = 2;} // for the Lagrange case

	    v_escape = Math.sqrt(3*(n-1)/r0); 
	    doIt();
	}

	public void destroy()
	{
	    timer.stop();
	    timer=null;
	}

	public void actionPerformed (ActionEvent event){
	}
	public void doIt ()
	{
	    int i, j, k;
	    double r03 = r0*r0*r0;
	    int K = pathx[0].length;
	    int k_paint = (int) K/100;
	    dt = 2*Math.PI/K;

	    System.out.println("n="+n+";");
	    System.out.println("x=[...");
	    for (j=0; j<n; j++) {
		System.out.println(p[j].x);
		System.out.println(p[j].y);
	    }
	    System.out.println("];");
	    System.out.println("v=[...");
	    for (j=0; j<n; j++) {
		System.out.println(p[j].vx);
		System.out.println(p[j].vy);
	    }
	    System.out.println("];");
	    System.out.println("a=[...");
	    for (j=0; j<n; j++) {
		p[j].ax = 0; p[j].ay = 0;
		for (i=0; i<n; i++) {
		    if (i != j) {
			double r3 = dist3(p[i], p[j]);
			if (r3<r03) r3=r03;
			p[j].ax -= (p[j].x - p[i].x)/r3;
			p[j].ay -= (p[j].y - p[i].y)/r3;
		    }
		}
		System.out.println(p[j].ax);
		System.out.println(p[j].ay);
	    }
	    System.out.println("];");

	    for (k=0; k<K; k++) {
		for (j=0; j<n; j++) {
		    p[j].x = pathx[j][k]; p[j].y = pathy[j][k];
		}
		for (j=0; j<n; j++) {
		    Avx[2*j  ][2*j  ] = 0;
		    Avx[2*j  ][2*j+1] = 0;
		    Avx[2*j+1][2*j  ] = 0;
		    Avx[2*j+1][2*j+1] = 0;
		    for (i=0; i<n; i++) {
			if (i != j) {
			    double r3 = dist3(p[i], p[j]);
			    double r2 = dist2(p[i], p[j]);
			    Avx[2*j  ][2*i  ] = 
				(1-3*(p[j].x-p[i].x)*(p[j].x-p[i].x)/r2)/r3
				;
			    Avx[2*j  ][2*i+1] = 
				(-3*(p[j].x-p[i].x)*(p[j].y-p[i].y)/r2)/r3
				;
			    Avx[2*j+1][2*i  ] = 
				(-3*(p[j].x-p[i].x)*(p[j].y-p[i].y)/r2)/r3
				;
			    Avx[2*j+1][2*i+1] = 
				(1-3*(p[j].y-p[i].y)*(p[j].y-p[i].y)/r2)/r3
				;
			    Avx[2*j  ][2*j  ] -= Avx[2*j  ][2*i  ];
			    Avx[2*j  ][2*j+1] -= Avx[2*j  ][2*i+1];
			    Avx[2*j+1][2*j  ] -= Avx[2*j+1][2*i  ];
			    Avx[2*j+1][2*j+1] -= Avx[2*j+1][2*i+1];
			}
		    }
		}
		for (j=0; j<2*n; j++) {
		    for (i=0; i<2*n; i++) {
			newLxx[i][j] = Lvx[i][j];
			newLxv[i][j] = Lvv[i][j];
			newLvx[i][j] = 0;
			newLvv[i][j] = 0;
			for (int kk=0; kk<2*n; kk++) {
			    newLvx[i][j] += Avx[i][kk]*Lxx[kk][j];
			    newLvv[i][j] += Avx[i][kk]*Lxv[kk][j];
			}
		    }
		}
		for (j=0; j<2*n; j++) {
		    for (i=0; i<2*n; i++) {
			Lxx[i][j] += dt*newLxx[i][j];
			Lxv[i][j] += dt*newLxv[i][j];
			Lvx[i][j] += dt*newLvx[i][j];
			Lvv[i][j] += dt*newLvv[i][j];
		    }
		}
	        if (k%k_paint==0) {paint(getGraphics());}
	    }
		//if (t<=2*Math.PI && t+dt>2*Math.PI) {
		    System.out.println("L=[...");
		    for (i=0; i<2*n; i++) {
			for (j=0; j<2*n; j++) {
			    System.out.print(Lxx[i][j]+" ");
			}
			for (j=0; j<2*n; j++) {
			    System.out.print(Lxv[i][j]+" ");
			}
			System.out.println();
		    }
		    for (i=0; i<2*n; i++) {
			for (j=0; j<2*n; j++) {
			    System.out.print(Lvx[i][j]+" ");
			}
			for (j=0; j<2*n; j++) {
			    System.out.print(Lvv[i][j]+" ");
			}
			System.out.println();
		    }
		    System.out.println("]");
		//}
	    double kinetic=0, potential=0, omega=0;
	    for (j=0; j<n; j++) {
		kinetic += (p[j].vx*p[j].vx+p[j].vy*p[j].vy);
		for (i=0; i<n; i++) {
		    if (i != j) {
			double r1 = dist(p[i], p[j]);
			potential -= 1/r1;
		    }
		}
		omega += p[j].x*p[j].vy - p[j].y*p[j].vx;
	    }
	    //System.out.println("energy = "+(kinetic+potential));
	    //System.out.println(",  omega = "+omega);
	}

	public void setAnimEffects(double dt, int warp)
	{
	    this.dt = dt;
	    this.warp = warp;
	}

	double dist( Body pi, Body pj )
	{
	    double r;
	    double xdiff = pi.x - pj.x;
	    double ydiff = pi.y - pj.y;
	    r = Math.sqrt(xdiff*xdiff + ydiff*ydiff);
	    return r;
	}

	double dist3( Body pi, Body pj )
	{
	    double r = dist(pi, pj);
	    return r*r*r;
	}

	double dist2( Body pi, Body pj )
	{
	    double r = dist(pi, pj);
	    return r*r;
	}

	/*
	public void repaint () { paint(); }
	public void update (Graphics g) { paint(); }
	public void paint (Graphics g) {paint();}
	*/

	public void paint (Graphics g) 
	{
	    int i, j;
	    double r;

	    GL.ginit(g, getSize().width, getSize().height, 
			    this,true);
	    cmax0 = 0;
	    for (j=0; j<n; j++) {
		double v = Math.sqrt(p[j].vx*p[j].vx + p[j].vy*p[j].vy);
		if (v > 10*v_escape) {p[j].escaped = true;}
		if (!p[j].escaped) {
		    if (p[j].x >  cmax0) cmax0 =  p[j].x;
		    if (p[j].x < -cmax0) cmax0 = -p[j].x;
		    if (p[j].y >  cmax0) cmax0 =  p[j].y;
		    if (p[j].y < -cmax0) cmax0 = -p[j].y;
		}
	    }
	    if (cmax0 > cmax) {
		cmax *= 2;
	    }
	    GL.ortho2( -cmax, cmax, -cmax, cmax);

	    GL.color(Color.black);
	    GL.clear();
	    GL.color(Color.gray);
	    for (j=0, r=0.5; j<7; j++, r*=2) {
		GL.circ(0,0,r);
		GL.drawString(r+"au", r/1.41, r/1.41, "CENTER", "CENTER");
	    }

	    GL.color(Color.white);
	    if (pathx != null) {
		for (i=0; i<pathx.length; i++) {
		    GL.move2(pathx[i][0],pathy[i][0]);
		    for (j=1; j<pathx[i].length; j++) {
			GL.draw2(pathx[i][j], pathy[i][j]);
		    }
		}
	    }

	    for (j=0; j<n; j++) {
		GL.color(p[j].col);
		// g.setXORMode(p[j].col);
		r = p[j].rad;
		if (r < cmax/200) r = cmax/200;
		GL.circf(p[j].x, p[j].y, r);
	    }

	    GL.swapbuffers();
	}
}
